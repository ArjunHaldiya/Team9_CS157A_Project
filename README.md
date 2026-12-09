# PriceScout

**Same product. Three stores. One winner.**

PriceScout is a price-comparison web app that shows what a product costs at **Best Buy, Target, and Walmart** side by side and flags the lowest price. It was built for **CS 157A (Database Management Systems) at San José State University** by Team 9.

## Features

### Guests (no account)
- Search the catalog by keyword, browse by category (Electronics, Household, Books, Other), and sort by price or store
- See each product's price at every store that carries it, with the lowest price highlighted
- Open a product detail page with its description, attributes, and links to buy at each store

### Customers (signed in)
- Register and sign in (passwords are salted and hashed, never stored in plain text)
- **Cart:** add a specific store's listing, change quantity, remove items. The cart is saved in the database
- **Price history chart:** see how each store's price has changed over time
- **Price drop alerts:** set a target price on any product; the alert triggers when a store's price drops to or below it
- **Account:** edit name and email, change password

### Admins
- **Dashboard** (\`/admin\`): catalog and customer activity summary (lowest price wins per store, products per category, most watched and most carted products)
- **Manage catalog:** add, edit, and delete products along with their category-specific attributes
- **Manage prices:** add, change, or remove a store's listing. Every price change is saved to price history
- **Manage users:** suspend, restore, or delete accounts

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Web | Jakarta Servlets 6.0 + JSP (Tomcat 10.1 or 11) |
| Database | MySQL 8 via JDBC (\`mysql-connector-j\`, bundled in \`WebContent/WEB-INF/lib\`) |
| Frontend | JSP, CSS, vanilla JavaScript. The price chart is server-rendered SVG, no chart library |
| IDE | Eclipse (Dynamic Web Project) |

## Project structure

\`\`\`
database/
  schema.sql                 Full schema, triggers, and seed data (run this to create the DB)
src/com/pricescout/
  dao/                       All SQL lives here (PreparedStatement only)
  filter/AuthFilter.java     Server-side sign-in and role checks
  model/                     Plain data classes
  servlet/                   One servlet per page or action
  util/                      Password hashing, HTML escaping, input parsing, price chart
WebContent/
  index.jsp                  Storefront (search, browse, compare)
  WEB-INF/views/             All other pages (product, cart, account, watchlist, admin...)
  css/style.css, js/main.js
\`\`\`

## Database

11 tables, designed from our ERD:

- **users**, **products**, and the ISA subclasses **electronics**, **household**, **books**
- **stores**, **price_listing** (one current price per product per store), **price_history** (weak entity of price_listing)
- **cart** (1:1 with users), **cart_item** (weak entity of cart), **price_alert**

Highlights:
- \`cart.cart_size\` and \`cart.total_cost\` are derived values kept correct by a stored procedure (\`refresh_cart_totals\`) and triggers on \`cart_item\` and \`price_listing\`, so they never go stale.
- Unique constraints enforce one listing per (product, store), one cart row per (cart, listing), and one alert per (user, product).
- Seed data: 12 users, 36 products, 3 stores, 66 listings, 30 history rows, 10 carts, 18 cart items, 12 alerts.

> **Note for developers:** don't \`JOIN cart\` inside an \`UPDATE\` or \`DELETE\` on \`cart_item\`. MySQL rejects it (error 1442) because the triggers update \`cart\`. Look up the \`cart_id\` first, then update or delete by \`cart_id\`.

## Running it locally (Eclipse + Tomcat + MySQL)

1. **Create the database.** In MySQL Workbench, open \`database/schema.sql\` and run the whole script. It drops and recreates the \`pricescout\` database, so re-run it any time the schema changes.
2. **Database login.** The app connects to \`localhost:3306/pricescout\` as \`root\` by default. To use different credentials without editing code, set these environment variables (in Eclipse: Run Configurations > your Tomcat server > Environment):

   | Variable | Default |
   |---|---|
   | \`PRICESCOUT_DB_URL\` | \`jdbc:mysql://localhost:3306/pricescout?...\` |
   | \`PRICESCOUT_DB_USER\` | \`root\` |
   | \`PRICESCOUT_DB_PASSWORD\` | the value in \`DBConnection.java\` |

3. **Import the project.** In Eclipse: File > Import > Existing Projects into Workspace, then select this folder.
4. **Add Tomcat.** Window > Preferences > Server > Runtime Environments > Add, and choose Apache Tomcat 10.1 or 11 with a Java 21 JDK.
5. **Run.** Right-click the project > Run As > Run on Server, then open **http://localhost:8080/PriceScout/**

## Running it in GitHub Codespaces (Docker)

\`\`\`bash
# 1. MySQL (pick any password)
docker run -d --name ps-mysql --network host -e MYSQL_ROOT_PASSWORD=<password> mysql:8.4
# wait ~30 seconds for MySQL to start, then load the schema
docker exec -i ps-mysql mysql -uroot -p<password> < database/schema.sql

# 2. Compile the app into a deployable folder
mkdir -p /tmp/ps-app && cp -r WebContent/. /tmp/ps-app/ && mkdir -p /tmp/ps-app/WEB-INF/classes
docker run --rm -v $PWD/src:/src:ro -v /tmp/ps-app:/app tomcat:10.1-jdk21 sh -c \
  'javac -d /app/WEB-INF/classes -cp "/usr/local/tomcat/lib/servlet-api.jar:/app/WEB-INF/lib/*" $(find /src -name "*.java")'

# 3. Tomcat
docker run -d --name ps-tomcat --network host -e PRICESCOUT_DB_PASSWORD=<password> \
  -v /tmp/ps-app:/usr/local/tomcat/webapps/PriceScout tomcat:10.1-jdk21
\`\`\`

Then open the forwarded port 8080 and go to \`/PriceScout/\`. After a Codespace restart, run \`docker start ps-mysql ps-tomcat\` (repeat step 2 first if \`/tmp/ps-app\` was cleared).

## Accounts for testing

- The seed users have placeholder password hashes, so **register a new account** to sign in.
- To make yourself an admin, run this in MySQL, then **sign out and back in**:
  \`\`\`sql
  UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
  \`\`\`

## Security

- Passwords are salted and hashed with PBKDF2-HMAC-SHA256
- Every query uses \`PreparedStatement\` parameters (no SQL built from user input)
- User-supplied text is HTML-escaped before it is shown
- Sign-in and admin access are checked on the server by \`AuthFilter\`, not just hidden in the UI
- The session id is rotated at login and after a password change; sessions expire after 30 minutes of inactivity

## Team 9

- Arjun Haldiya (Team Lead)
- Archi Patel
- Dylan Wong
