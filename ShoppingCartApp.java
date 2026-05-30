import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class ShoppingCartApp {

    static final String URL = "jdbc:mysql://localhost:3306/shopping_db";
    static final String USER = "root";
    static final String PASS = System.getenv("DB_PASSWORD");

    public static void main(String[] args) {
        try (Connection conn = DriverManager.getConnection(URL, USER, PASS);
                Scanner sc = new Scanner(System.in)) {

            System.out.println("╔══════════════════════════════╗");
            System.out.println("║   Shopping Cart Application  ║");
            System.out.println("╚══════════════════════════════╝");

            // Customer login
            System.out.print("\nEnter your Customer ID: ");
            int custId = Integer.parseInt(sc.nextLine().trim());

            // Fetch and show customer info
            String custInfo = "SELECT name, wallet_balance FROM Customer WHERE customer_id = ?";
            String custName = "";
            double wallet = 0;
            try (PreparedStatement ps = conn.prepareStatement(custInfo)) {
                ps.setInt(1, custId);
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) {
                    System.out.println("Customer not found.");
                    return;
                }
                custName = rs.getString("name");
                wallet = rs.getDouble("wallet_balance");
            }
            System.out.printf("Welcome, %s! Wallet: ₹%.2f%n", custName, wallet);

            // Get cart_id for this customer
            int cartId = getOrCreateCart(conn, custId);

            // Main menu
            boolean running = true;
            while (running) {
                System.out.println("\n─── Menu ───────────────────────");
                System.out.println(" 1. Add product(s) to cart");
                System.out.println(" 2. View cart");
                System.out.println(" 3. Modify cart");
                System.out.println(" 4. Checkout");
                System.out.println(" 5. Exit");
                System.out.println("────────────────────────────────");
                System.out.print("Choice: ");

                int choice = Integer.parseInt(sc.nextLine().trim());
                switch (choice) {
                    case 1 -> addToCart(conn, sc, cartId);
                    case 2 -> viewCart(conn, cartId);
                    case 3 -> modifyCart(conn, sc, cartId);
                    case 4 -> checkout(conn, sc, custId, cartId);
                    case 5 -> running = false;
                    default -> System.out.println("Invalid option.");
                }
            }
            System.out.println("Thank you for shopping!");

        } catch (SQLException e) {
            System.err.println("DB Error: " + e.getMessage());
        }
    }

    // ── Helper: get or create cart ───────────────────────────────────────────
    static int getOrCreateCart(Connection conn, int custId) throws SQLException {
        String q = "SELECT cart_id FROM Cart WHERE customer_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setInt(1, custId);
            ResultSet rs = ps.executeQuery();
            if (rs.next())
                return rs.getInt("cart_id");
        }
        // Create cart if none exists
        String ins = "INSERT INTO Cart (customer_id) VALUES (?)";
        try (PreparedStatement ps = conn.prepareStatement(ins, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, custId);
            ps.executeUpdate();
            ResultSet keys = ps.getGeneratedKeys();
            keys.next();
            return keys.getInt(1);
        }
    }

    // ──  Add product(s) to cart ──────────────────────────────────
    static void addToCart(Connection conn, Scanner sc, int cartId) throws SQLException {

        // Show available products
        System.out.println("\n── Available Products ──────────────────────────");
        System.out.printf("  %-4s %-20s %10s %8s%n", "ID", "Product", "Price(₹)", "Stock");
        System.out.println("  " + "─".repeat(46));
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery(
                        "SELECT product_id, name, price, stock_count FROM Product WHERE stock_count > 0")) {
            while (rs.next())
                System.out.printf("  %-4d %-20s %10.2f %8d%n",
                        rs.getInt(1), rs.getString(2),
                        rs.getDouble(3), rs.getInt(4));
        }

        boolean addMore = true;
        while (addMore) {
            System.out.print("\nEnter Product ID (0 to stop): ");
            int prodId = Integer.parseInt(sc.nextLine().trim());
            if (prodId == 0)
                break;

            System.out.print("Enter Quantity: ");
            int qty = Integer.parseInt(sc.nextLine().trim());

            
            String stockQ = "SELECT name, price, stock_count FROM Product WHERE product_id = ?";
            try (PreparedStatement ps = conn.prepareStatement(stockQ)) {
                ps.setInt(1, prodId);
                ResultSet rs = ps.executeQuery();
                if (!rs.next()) {
                    System.out.println("  ✗ Product not found.");
                    continue;
                }

                int stock = rs.getInt("stock_count");
                if (qty <= 0) {
                    System.out.println("  ✗ Quantity must be > 0.");
                    continue;
                }
                if (qty > stock) {
                    System.out.printf("  ✗ Not enough stock. Available: %d%n", stock);
                    continue;
                }

                
                String upsert = """
                        INSERT INTO Cart_Item (cart_id, product_id, quantity)
                        VALUES (?, ?, ?)
                        ON DUPLICATE KEY UPDATE quantity = quantity + VALUES(quantity)
                        """;
                try (PreparedStatement pi = conn.prepareStatement(upsert)) {
                    pi.setInt(1, cartId);
                    pi.setInt(2, prodId);
                    pi.setInt(3, qty);
                    pi.executeUpdate();
                }

                
                String deductStock = "UPDATE Product SET stock_count = stock_count - ? WHERE product_id = ?";
                try (PreparedStatement pu = conn.prepareStatement(deductStock)) {
                    pu.setInt(1, qty);
                    pu.setInt(2, prodId);
                    pu.executeUpdate();
                }

                System.out.printf("  ✓ Added %d x '%s' to cart.%n", qty, rs.getString("name"));
            }

            System.out.print("Add another product? (y/n): ");
            addMore = sc.nextLine().trim().equalsIgnoreCase("y");
        }
    }

    
    static double viewCart(Connection conn, int cartId) throws SQLException {
        String q = """
                SELECT p.name, ci.quantity, p.price, (ci.quantity * p.price) AS subtotal
                FROM Cart_Item ci
                JOIN Product p ON ci.product_id = p.product_id
                WHERE ci.cart_id = ?
                """;
        System.out.println("\n── Your Cart ───────────────────────────────────");
        System.out.printf("  %-20s %6s %10s %12s%n", "Product", "Qty", "Price(₹)", "Subtotal(₹)");
        System.out.println("  " + "─".repeat(52));

        double total = 0;
        boolean empty = true;
        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setInt(1, cartId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                empty = false;
                double sub = rs.getDouble("subtotal");
                total += sub;
                System.out.printf("  %-20s %6d %10.2f %12.2f%n",
                        rs.getString("name"), rs.getInt("quantity"),
                        rs.getDouble("price"), sub);
            }
        }
        if (empty) {
            System.out.println("  Cart is empty.");
            return 0;
        }
        System.out.println("  " + "─".repeat(52));
        System.out.printf("  %-38s %12.2f%n", "TOTAL", total);
        return total;
    }

    // ──  Checkout ─────────────────────────────────────────────────
    static void checkout(Connection conn, Scanner sc, int custId, int cartId) throws SQLException {

        double total = viewCart(conn, cartId);
        if (total == 0) {
            System.out.println("Cannot checkout with empty cart.");
            return;
        }

        // Fetch wallet balance
        double walletBal;
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT wallet_balance FROM Customer WHERE customer_id = ?")) {
            ps.setInt(1, custId);
            ResultSet rs = ps.executeQuery();
            rs.next();
            walletBal = rs.getDouble("wallet_balance");
        }

        System.out.printf("%nWallet Balance: ₹%.2f%n", walletBal);

        // VALIDATION: check wallet has enough balance
        if (walletBal < total) {
            System.out.printf("✗ Insufficient wallet balance. Need ₹%.2f more.%n", total - walletBal);
            System.out.print("Auto-remove expensive items to fit your wallet? (y/n): ");
            if (sc.nextLine().trim().equalsIgnoreCase("y")) {
                total = autoAdjustCart(conn, cartId, walletBal);
                if (total == 0) {
                    System.out.println("Cart is empty after adjustment. Nothing to checkout.");
                    return;
                }
                System.out.println("\n✓ Cart adjusted! Here is your updated cart:");
                total = viewCart(conn, cartId);
            } else {
                System.out.println("Checkout cancelled. Your cart is unchanged.");
                return;
            }
        }

        System.out.print("Confirm checkout? (y/n): ");
        if (!sc.nextLine().trim().equalsIgnoreCase("y")) {
            System.out.println("Checkout cancelled.");
            return;
        }

        conn.setAutoCommit(false); // begin transaction
        try {
            
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Customer SET wallet_balance = wallet_balance - ? WHERE customer_id = ?")) {
                ps.setDouble(1, total);
                ps.setInt(2, custId);
                ps.executeUpdate();
            }

            
            int billId;
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO Bill (customer_id, bill_date, total_amount) VALUES (?, CURRENT_DATE, ?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, custId);
                ps.setDouble(2, total);
                ps.executeUpdate();
                ResultSet keys = ps.getGeneratedKeys();
                keys.next();
                billId = keys.getInt(1);
            }

            //  Create Bill_Items from Cart_Items (composition)
            String cartItems = """
                    SELECT ci.product_id, ci.quantity, p.price
                    FROM Cart_Item ci
                    JOIN Product p ON ci.product_id = p.product_id
                    WHERE ci.cart_id = ?
                    """;
            try (PreparedStatement ps = conn.prepareStatement(cartItems)) {
                ps.setInt(1, cartId);
                ResultSet rs = ps.executeQuery();
                String insertBillItem = "INSERT INTO Bill_Item (bill_id, product_id, quantity, unit_price) VALUES (?,?,?,?)";
                try (PreparedStatement pi = conn.prepareStatement(insertBillItem)) {
                    while (rs.next()) {
                        pi.setInt(1, billId);
                        pi.setInt(2, rs.getInt("product_id"));
                        pi.setInt(3, rs.getInt("quantity"));
                        pi.setDouble(4, rs.getDouble("price"));
                        pi.addBatch();
                    }
                    pi.executeBatch();
                }
            }

            // 
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM Cart_Item WHERE cart_id = ?")) {
                ps.setInt(1, cartId);
                ps.executeUpdate();
            }

            conn.commit();

            
            printBill(conn, billId, total, walletBal);

        } catch (SQLException e) {
            conn.rollback();
            System.err.println("Checkout failed — rolled back. " + e.getMessage());
        } finally {
            conn.setAutoCommit(true);
        }
    }

    // ── USE CASE 3: Modify Cart ────────────────────────────────────────────────
    static void modifyCart(Connection conn, Scanner sc, int cartId) throws SQLException {

        // Show cart with row numbers
        String q = """
            SELECT ci.cart_item_id, ci.product_id, p.name, ci.quantity, p.price, p.stock_count,
                   (ci.quantity * p.price) AS subtotal
            FROM Cart_Item ci
            JOIN Product p ON ci.product_id = p.product_id
            WHERE ci.cart_id = ?
            ORDER BY p.name
            """;

        List<int[]> rows = new ArrayList<>();  // [cart_item_id, product_id, quantity, stock]
        List<String> names = new ArrayList<>();

        System.out.println("\n── Cart Items ──────────────────────────────────");
        System.out.printf("  %-3s %-20s %6s %10s %12s%n", "#", "Product", "Qty", "Price(₹)", "Subtotal(₹)");
        System.out.println("  " + "─".repeat(55));

        int idx = 1;
        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setInt(1, cartId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                rows.add(new int[]{ rs.getInt("cart_item_id"),
                                    rs.getInt("product_id"),
                                    rs.getInt("quantity"),
                                    rs.getInt("stock_count") });
                names.add(rs.getString("name"));
                System.out.printf("  %-3d %-20s %6d %10.2f %12.2f%n",
                    idx++, rs.getString("name"), rs.getInt("quantity"),
                    rs.getDouble("price"), rs.getDouble("subtotal"));
            }
        }

        if (rows.isEmpty()) { System.out.println("  Cart is empty."); return; }
        System.out.println("  " + "─".repeat(55));

        System.out.print("\nEnter item # to modify (0 to cancel): ");
        int pick = Integer.parseInt(sc.nextLine().trim());
        if (pick <= 0 || pick > rows.size()) { System.out.println("Cancelled."); return; }

        int[] item     = rows.get(pick - 1);
        int cartItemId = item[0];
        int prodId     = item[1];
        int oldQty     = item[2];
        int stock      = item[3];
        String name    = names.get(pick - 1);

        System.out.println("\n  a. Remove item from cart");
        System.out.println("  b. Change quantity");
        System.out.print("Choose (a/b): ");
        String action = sc.nextLine().trim().toLowerCase();

        if (action.equals("a")) {
            // Remove item entirely & restore stock
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM Cart_Item WHERE cart_item_id = ?")) {
                ps.setInt(1, cartItemId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Product SET stock_count = stock_count + ? WHERE product_id = ?")) {
                ps.setInt(1, oldQty); ps.setInt(2, prodId);
                ps.executeUpdate();
            }
            System.out.printf("  ✓ '%s' removed from cart.%n", name);

        } else if (action.equals("b")) {
            System.out.printf("  Current quantity: %d | Available stock: %d%n", oldQty, stock);
            System.out.print("  Enter new quantity: ");
            int newQty = Integer.parseInt(sc.nextLine().trim());

            if (newQty <= 0) {
                System.out.println("  ✗ Quantity must be > 0. Use 'a' to remove item.");
                return;
            }
            int diff = newQty - oldQty;  // positive = need more stock, negative = return stock
            if (diff > stock) {
                System.out.printf("  ✗ Not enough stock. Only %d more available.%n", stock);
                return;
            }
            // Update cart quantity
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Cart_Item SET quantity = ? WHERE cart_item_id = ?")) {
                ps.setInt(1, newQty); ps.setInt(2, cartItemId);
                ps.executeUpdate();
            }
            // Adjust stock (+diff deducts if positive, restores if negative)
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Product SET stock_count = stock_count - ? WHERE product_id = ?")) {
                ps.setInt(1, diff); ps.setInt(2, prodId);
                ps.executeUpdate();
            }
            System.out.printf("  ✓ '%s' quantity updated: %d → %d%n", name, oldQty, newQty);
        } else {
            System.out.println("  Invalid choice.");
        }

        // Show updated cart
        System.out.println();
        viewCart(conn, cartId);
    }

    // ── AUTO-ADJUST CART: Remove most expensive items until total fits wallet ──
    static double autoAdjustCart(Connection conn, int cartId, double walletBal) throws SQLException {
        String q = """
            SELECT ci.cart_item_id, ci.product_id, ci.quantity, p.name, p.price,
                   (ci.quantity * p.price) AS subtotal
            FROM Cart_Item ci
            JOIN Product p ON ci.product_id = p.product_id
            WHERE ci.cart_id = ?
            ORDER BY subtotal DESC
            """;

        List<int[]> items    = new ArrayList<>();
        List<Double> subs    = new ArrayList<>();
        List<String> names   = new ArrayList<>();
        double total = 0;

        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setInt(1, cartId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                items.add(new int[]{ rs.getInt("cart_item_id"),
                                     rs.getInt("product_id"),
                                     rs.getInt("quantity") });
                subs.add(rs.getDouble("subtotal"));
                names.add(rs.getString("name"));
                total += rs.getDouble("subtotal");
            }
        }

        System.out.println("\n  Removing items (most expensive first)...");
        for (int i = 0; i < items.size() && total > walletBal; i++) {
            int[] item = items.get(i);
            double sub = subs.get(i);

            // Remove item from cart
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM Cart_Item WHERE cart_item_id = ?")) {
                ps.setInt(1, item[0]);
                ps.executeUpdate();
            }
            // Restore stock
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE Product SET stock_count = stock_count + ? WHERE product_id = ?")) {
                ps.setInt(1, item[2]);
                ps.setInt(2, item[1]);
                ps.executeUpdate();
            }

            total -= sub;
            System.out.printf("  ✗ Removed '%-20s' (₹%8.2f) | Remaining total: ₹%.2f%n",
                    names.get(i), sub, total);
        }
        return total;
    }

    // ── Print final bill ─────────────────────────────────────────────────────
    static void printBill(Connection conn, int billId, double total, double prevBalance)
            throws SQLException {
        System.out.println("\n╔══════════════════════════════════════════════╗");
        System.out.printf("║         BILL #%-5d                          ║%n", billId);
        System.out.println("╠══════════════════════════════════════════════╣");

        String q = """
                SELECT p.name, bi.quantity, bi.unit_price, (bi.quantity * bi.unit_price) AS subtotal
                FROM Bill_Item bi
                JOIN Product p ON bi.product_id = p.product_id
                WHERE bi.bill_id = ?
                """;
        try (PreparedStatement ps = conn.prepareStatement(q)) {
            ps.setInt(1, billId);
            ResultSet rs = ps.executeQuery();
            System.out.printf("  %-20s %4s %10s %12s%n", "Item", "Qty", "Rate(₹)", "Amount(₹)");
            System.out.println("  " + "─".repeat(50));
            while (rs.next()) {
                System.out.printf("  %-20s %4d %10.2f %12.2f%n",
                        rs.getString("name"), rs.getInt("quantity"),
                        rs.getDouble("unit_price"), rs.getDouble("subtotal"));
            }
        }
        System.out.println("  " + "─".repeat(50));
        System.out.printf("  %-36s %12.2f%n", "TOTAL CHARGED", total);
        System.out.printf("  %-36s %12.2f%n", "Previous Wallet Balance", prevBalance);
        System.out.printf("  %-36s %12.2f%n", "Remaining Wallet Balance", prevBalance - total);
        System.out.println("╚══════════════════════════════════════════════╝");
    }
}
