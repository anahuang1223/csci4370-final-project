CSCI 4370 (Database Management): Term Project

Project Title: Product Safety Monitor

Group ID: 6


=============
== Members ==
=============

1. Travis Burton
- Implemented recall matching, alerts, and alert history
- Implemented UPC indexing and performance testing
- Other: perf.txt

2. Ana Huang
- Integrated Gemini AI for receipt scanning and product extraction
- Implemented receipt review, receipt history, and receipt details
- Other: datasource.txt, ddl.sql, db_design.pdf: initial database design

3. Leen Quazi
- Implemented recall browsing, searching, filtering, and recall details
- Implemented indexing and performance testing
- Other: perf.txt, generated seed data for data.sql

4. Sach Shrestha
- Implemented user login, registration, authentication, and secure password hashing using BCrypt
- Implemented profile management and account deletion
- Other: security.txt, db_design.pdf: designed ER diagram

5. Leanne Wong
- Implemented inventory CRUD operations, searching and filtering
- Implemented inventory analytics and product ownership checks
- Other: prelim.pdf, ddl.sql, demo data for data.sql, README.txt, db_design.pdf: normalization


=======================
== Technologies Used ==
=======================

Backend: Java 21, Spring Boot, Spring Web MVC, JDBC, Spring JDBC,
Spring Security Crypto, MySQL Connector/J, Jackson, Maven,

Frontend: React, TypeScript, JavaScript, HTML, CSS,
React Router, Vite, Node.js, npm

Database: MySQL 8.4, Docker

AI Integration: Google Gemini API (for receipt scanning)


===================
== Database Info ==
===================

Database Name: dbfinalproject
Database Username: dbuser
Database Password: dbpassword

MySQL Root Password: rootpassword
Docker Container: dbfinalproject-mysql


===================
== Test Accounts ==
===================
Login with email and password

(1)
Username: ThomK
Email: katherine_thompson@email.com
Password: kThomp!4546

(2)
Username: Herbie46
Email: herbert_sinclair@email.com
Password: HerbieRoom#46

(3)
Username: whosMary
Email: mary_jones@email.com
Password: mj58$imon


========================
== Setup Instructions ==
========================

The commands are intended for Windows Command Prompt. 
The database must be empty before importing the seed data.

1. .env file

    From the project root, copy .env.example into .env:

    # Command:
    copy .env.example .env

    Set GEMINI_API_KEY (in your .env file) to a valid Gemini API Key.

2. Start Docker, then start the MySQL container and copy our SQL files:

    # Commands:
    docker compose up -d
    docker compose cp database/schema/ddl.sql mysql:/tmp/ddl.sql
    docker compose cp database/seeds/data.sql mysql:/tmp/data.sql

3. In MySQL:

    # Run this command to open MySQL:
    docker exec -it dbfinalproject-mysql mysql --default-character-set=utf8mb4 -u root -p

    For the password, enter: "rootpassword" when prompted (without the quotes)


    To populate the database, run these:

    # Commands:
    source /tmp/ddl.sql;
    source /tmp/data.sql;

    Exit MySQL and stay in the root folder.

4. Compile and Run Application

    # Commands:
    cd backend
    mvnw.cmd clean compile
    mvnw.cmd spring-boot:run

    Leave this terminal running. Open another terminal, and go to the root folder:

    # Commands:
    cd frontend
    npm install
    npm run build
    npm run dev

5. Open Application:

    http://localhost:5173/

    If a different port is assigned, use the local URL
    displayed in your own frontend terminal.



===========================
== Deliverable Locations ==
===========================

- prelim.pdf: root
- db_design.pdf: root
- ddl.sql: /database/schema/ddl.sql
- data.sql: /database/seeds/data.sql
- datasource.txt: root
- queries.sql: /database/queries/queries.sql
- perf.txt: root
- security.txt: root
- demo video: root
- working code: /backend, /frontend
- readme.txt: root
- group member contribution form: root
