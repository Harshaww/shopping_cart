#!/bin/bash
set -e


echo "Enter your local MySQL root password:"
read -s DB_PASS

echo ">>> Loading schema..."
mysql -u root -p"$DB_PASS" < schema.sql
echo ">>> Schema loaded!"

echo ">>> Verifying data..."
mysql -u root -p"$DB_PASS" -e "USE shopping_db; SELECT * FROM Customer; SELECT * FROM Product;"
echo ">>> All done! DB is ready."