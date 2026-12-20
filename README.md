# 📚 Smart Library Management System - Java

A single-file, runnable Smart Library Management System built in **Java 17+** with zero external dependencies.

It manages books, users, loans, waitlists, fines and reports using OOP + Design Patterns - just like a real library system.

## ✨ Features

- 📖 Add Book with ISBN validation
- 📋 List All Books
- 🔍 Search Books by Title / Author / ISBN / Category
- 👤 Register User - Member / Librarian / Admin
- 📋 List Users with Role Privileges
- 📚 Borrow Book (with borrow limit check)
- ↩️ Return Book (with automatic fine calculation)
- 📊 View Active Loans
- ⏳ Join Reservation Waitlist
- 💰 Change Fine Strategy at Runtime
- 📈 Reports - Most Borrowed Books & Overdue Loans
- 🧾 Member Loan History

## 🎯 OOP Concepts Demonstrated

- **Encapsulation:** All fields `private`, accessed via getters / setters with validation
- **Inheritance:** `Member`, `Librarian`, `Admin` inherit from abstract `User`
- **Polymorphism:** `getMaxBorrowLimit()`, `getLoanDurationDays()` overridden per role
- **Abstraction:** `User`, `SearchStrategy`, `FineStrategy`, `NotificationChannel` are abstract / interfaces
- **Composition:** `Loan` is composed of User + Book + Dates + Fine

## 🏗️ Design Patterns Used

- **Singleton:** `LibraryRepository` - single shared in-memory database
- **Factory + Builder:** `BookFactory.builder()` - clean, validated Book creation
- **Strategy:** `FineStrategy` (Daily / Flat / No Fine) + `SearchStrategy` (Title / Author / ISBN / Category)
- **Observer:** `NotificationService` notifies next waitlisted user when a book becomes available
- **Value Objects:** `ISBN` and `Money` as `record` with built-in validation

## 👥 User Roles & Limits

| Role | Max Borrow | Loan Duration | Privileges |
| --- | --- | --- | --- |
| Member | 5 books | 14 days | Borrow, join waitlists, notifications |
| Librarian | 10 books | 30 days | Manage catalog/loans, staff fine exemption |
| Admin | 15 books | 30 days | Full system access, staff fine exemption |

## 💰 Fine Strategies

1. **Daily Fine:** $1.50 / day overdue (default)
2. **Flat Fine:** $10.00 once overdue
3. **No Fine:** $0.00

Staff (Librarian / Admin) are exempt from fines.

## 📁 Project Structure
