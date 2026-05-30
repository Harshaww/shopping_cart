# Console-Based Shopping Cart Application 🛒

A robust, console-based Java application that simulates an e-commerce shopping cart and billing system. It uses JDBC to interact with a normalized MySQL database, handling customer wallets, product inventory, active carts, and itemized receipt generation.

## 🚀 Features
* **Customer Sessions:** Log in with a unique Customer ID to view real-time wallet balances.
* **Inventory Management:** Database-driven catalog for tracking item availability and pricing.
* **Dynamic Cart:** Add items to a personalized shopping cart linked to your customer profile.
* **Automated Billing:** Generates an itemized, console-formatted receipt with calculated subtotals and grand totals.
* **Automated DB Setup:** Includes a bash script to instantly initialize the database, tables, and dummy data.

## 🛠️ Tech Stack
* **Language:** Java (Core)
* **Database:** MySQL
* **Connectivity:** JDBC (`mysql-connector-j-8.3.0.jar`)
* **Automation:** Bash (for DB schema loading)

## 📂 Project Structure
* `ShoppingCartApp.java` - The main Java source code for the application.
* `schema.sql` - The MySQL database schema, including table creation and sample data insertion.
* `setup_mysql.sh` - A Bash script to automatically load the schema into MySQL.
* `UML_DIAGRAM.jpg` - Visual documentation of the database and system architecture.

---

## ⚙️ Setup and Installation

### 1. Prerequisites
Make sure you have the following installed on your system:
* Java Development Kit (JDK 8 or higher)
* MySQL Server
* The MySQL Connector/J `.jar` file (placed in the project directory or your classpath)

### 2. Database Configuration
To set up the `shopping_db` database, tables, and sample data, you can use the provided bash script.

Make the script executable and run it:
```bash
chmod +x setup_mysql.sh
./setup_mysql.sh
