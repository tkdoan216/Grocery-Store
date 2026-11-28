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

The browser sends HTTP requests through `js/api.js` to the Java controllers. The controllers validate requests, check permissions, and call the DAO layer when they need to read or write data. The JDBC implementations run SQL in MySQL, and HikariCP manages the connection pool.

```text
Web UI → js/api.js → Java controllers → JDBC DAOs → MySQL
```

The four main controllers are `LoginController`, `CustomerController`, `ManagerController`, and `DeliverymanController`. `grocerystore.Main` starts the HTTP server and registers the API routes.

| Path | Contents |
| --- | --- |
| [src/grocerystore/](src/grocerystore/) | Java application entry point, models, controllers, and JDBC DAOs. |
| [src/admin/](src/admin/) | Terminal utilities for database initialization and staff account management. |
| [grocerystore-web-main/](grocerystore-web-main/) | HTML pages, styles, and JavaScript. |
| [database/](database/) | MySQL schema, demo seed, and demo snapshot. |
| [lib/](lib/) | MySQL Connector/J, Gson, jBCrypt, HikariCP, and SLF4J. |
| [Dockerfile](Dockerfile) | Java 17 build and runtime configuration for deployment. |

## Run locally on Windows

Install JDK 17 and start MySQL. Create an empty database named `grocery_store`. Use a MySQL account with permission to create tables and triggers in that database. Open PowerShell in the project root and run:

The Java initializer uses `database/schema.sql` for both local MySQL and Railway. After initializing the database, select it in MySQL Workbench and run `database/seed.sql` if you want sample data. It adds catalog data and demo orders when the corresponding demo accounts exist. `database/grocery_store.sql` is a demo snapshot with fictional account and address data. The accounts are disabled and the dump contains no password hashes. Import it only into an empty demo database. Use `schema.sql` for the current application.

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

java -cp 'out;lib/*' grocerystore.Main
```

Open [http://127.0.0.1:8080/](http://127.0.0.1:8080/). Customers can register on the website. To create a local Manager or Deliveryman account, stop the server, run the following command in the same terminal, and then start `grocerystore.Main` again:

```powershell
java -cp 'out;lib/*' admin.CreateStaff
```

A fresh database starts with an empty catalog. Sign in as Manager to add a category and product before testing checkout.
