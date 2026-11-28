# Grocery Store Management System

A web application for a Java OOP course project. Customers can place orders, managers can run the store, and delivery staff can update assigned orders. The application uses Java 17, MySQL, and a browser interface built with HTML, CSS, and JavaScript.

[Open the deployed application](https://secure-perception-production.up.railway.app/)

## Features

| Role | What they can do |
| --- | --- |
| Customer | Register, sign in, browse products, manage a cart, place an order, and track its status. |
| Manager | Manage products and categories, restock inventory by batch, assign delivery staff, and view sales reports. |
| Deliveryman | View assigned orders and mark them as being delivered or delivered. |

## Architecture

The browser calls the Java HTTP API. Java endpoints validate requests and check permissions. The DAO classes run SQL through JDBC to read and update MySQL. HikariCP lets the application reuse database connections.

| Path | Contents |
| --- | --- |
| [src/](src/) | Java endpoints, controllers, JDBC DAOs, and terminal utilities. |
| [grocerystore-web-main/](grocerystore-web-main/) | HTML pages, styles, and JavaScript. |
| [database/](database/) | Separate local and hosted schemas, account directory setup, and optional seed data. |
| [lib/](lib/) | MySQL Connector/J, Gson, jBCrypt, HikariCP, and SLF4J. |
| [Dockerfile](Dockerfile) | Java 17 build and runtime configuration for deployment. |

## Run locally on Windows

Install JDK 17 and start MySQL. Create an empty database named `grocery_store`. Use a MySQL account with permission to create tables and triggers in that database. Open PowerShell in the project root and run:

For a fresh local database, run `database/schema.sql`, then `database/seed.sql` in MySQL Workbench. The seed file adds catalog data and three sample orders when its demo users already exist. It does not add passwords or reset existing data. `database/hosted-schema.sql` is used by the Railway app and is intentionally separate from the local schema. The app deployment uses `database/account-directories.sql` for the customer and staff directory tables.

```powershell
$env:GROCERY_DB_URL = 'jdbc:mysql://localhost:3306/grocery_store'
$env:GROCERY_DB_USER = Read-Host 'MySQL username'
$dbPassword = Read-Host 'MySQL password' -AsSecureString
$env:GROCERY_DB_PASSWORD = [System.Net.NetworkCredential]::new('', $dbPassword).Password

$javaFiles = Get-ChildItem -LiteralPath .\src -Recurse -Filter '*.java' -File
javac -encoding UTF-8 -cp 'lib/*' -d out $javaFiles.FullName
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }

java -cp 'out;lib/*' admin.InitializeDatabase
if ($LASTEXITCODE -ne 0) { throw 'Database initialization failed.' }

java -cp 'out;lib/*' Main
```

Open [http://127.0.0.1:8080/](http://127.0.0.1:8080/). Customers can register on the website. To create a local Manager or Deliveryman account, stop the server, run the following command in the same terminal, and then start `Main` again:

```powershell
java -cp 'out;lib/*' admin.CreateStaff
```

A fresh database starts with an empty catalog. Sign in as Manager to add a category and product before testing checkout.
