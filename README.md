# Daily-Expenses-Tracker-Spendee

Java 21 + Spring Boot MVC + MySQL full-stack web application for tracking daily expenses and savings goals.

## MVC Architecture

- **Model (`src/main/java/com/spendee/model/` & `dto/`):** JPA entities (`User`, `Expense`) and MVC form/view models (`SignupForm`, `ProfileForm`, `IndexViewModel`, `DashboardViewModel`).
- **View (`src/main/resources/templates/` & `static/`):** Thymeleaf HTML views (`index.html`, `dashboard.html`, `login.html`, `signup.html`, `userdetails.html`, `settings.html`, `edit_details.html`, `fragments.html`) with CSS (`style.css`, `dashboard.css`) and JS (`script.js`).
- **Controller (`src/main/java/com/spendee/controller/`):** Thin Spring MVC controllers (`AuthController`, `ExpenseController`, `DashboardController`, `ProfileController`).
- **Service (`src/main/java/com/spendee/service/`):** Business logic and validation (`AuthService`, `ExpenseService`, `DashboardService`, `ProfileService`, `ValidationService`, `CurrentUserService`).
- **Repository (`src/main/java/com/spendee/repository/`):** Spring Data JPA persistence (`UserRepository`, `ExpenseRepository`) connected to MySQL.

## Prerequisites
- Java 21+
- Maven 3.9+
- MySQL server running locally (configured via `.env` or environment variables `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER`, `MYSQL_PASSWORD`)

## Run
```bash
mvn spring-boot:run
```
Then open `http://localhost:5000`.

## Test
```bash
mvn test
```
