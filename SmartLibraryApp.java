import java.util.Currency;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Queue;
import java.util.Scanner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Single-file runnable Smart Library Management System (Java 17+, zero external dependencies).
 */
public class SmartLibraryApp {

    public static void main(String[] args) {
        LibraryRepository repository = LibraryRepository.getInstance();
        NotificationService notificationService = new NotificationService(new ConsoleNotificationChannel());
        UserService userService = new UserService(repository);
        BookService bookService = new BookService(repository);
        FineService fineService = new FineService(new DailyFineStrategy(Money.ofUsd(1.50)));
        LoanService loanService = new LoanService(repository, userService, fineService, notificationService);
        ReportService reportService = new ReportService(repository, fineService);

        seedSampleData(bookService, userService, loanService);

        if (args.length > 0 && args[0].equalsIgnoreCase("--demo")) {
            runAutomatedDemo(bookService, userService, loanService, fineService, reportService);
            return;
        }

        runConsoleMenu(bookService, userService, loanService, fineService, reportService);
    }

    private static void seedSampleData(
            BookService bookService,
            UserService userService,
            LoanService loanService
    ) {
        userService.registerUser(new Member("M-01", "Ayesha Siddiqui", "ayesha@example.com"));
        userService.registerUser(new Member("M-02", "Bilal Hussain", "bilal@example.com"));
        userService.registerUser(new Librarian("L-01", "Tariq Mehmood", "tariq@example.com"));
        userService.registerUser(new Admin("A-01", "Nadia Raza", "nadia@example.com"));

        bookService.addBook(BookFactory.builder()
                .isbn("9780132350884")
                .title("Clean Code")
                .author("Robert C. Martin")
                .category(BookCategory.TECHNOLOGY)
                .totalCopies(2)
                .build());

        bookService.addBook(BookFactory.builder()
                .isbn("9780201633610")
                .title("Design Patterns")
                .author("Erich Gamma")
                .category(BookCategory.TECHNOLOGY)
                .totalCopies(1)
                .build());

        bookService.addBook(BookFactory.builder()
                .isbn("9780140449136")
                .title("Crime and Punishment")
                .author("Fyodor Dostoevsky")
                .category(BookCategory.FICTION)
                .totalCopies(2)
                .build());

        // Issue 1 copy of Design Patterns so waitlist/auto-assignment can be tested right away
        loanService.issueBook("M-01", "9780201633610", LocalDate.now().minusDays(20));
    }

    private static void runAutomatedDemo(
            BookService bookService,
            UserService userService,
            LoanService loanService,
            FineService fineService,
            ReportService reportService
    ) {
        System.out.println("=== SMART LIBRARY AUTOMATED DEMO ===");
        System.out.println("Books: " + bookService.getAllBooks().size());
        System.out.println("Users: " + userService.getAllUsers().size());

        boolean queued = loanService.joinReservationQueue("M-02", "9780201633610");
        System.out.println("M-02 joined waitlist for Design Patterns: " + queued);

        Loan m1Loan = loanService.getActiveLoans().get(0);
        Loan returned = loanService.returnBook(m1Loan.getLoanId(), LocalDate.now());
        System.out.println("Returned loan: " + returned.getLoanId() + ", Fine: " + returned.getFineAccrued());

        fineService.setFineStrategy(new FlatFineStrategy(Money.ofUsd(10.00)));
        System.out.println("Switched fine strategy to: " + fineService.getActiveStrategyName());

        System.out.println("\n--- Most Borrowed Report ---");
        reportService.getMostBorrowedBooks().forEach(System.out::println);

        System.out.println("\n--- Member History (M-01) ---");
        reportService.getMemberHistory("M-01", userService).forEach(System.out::println);
    }

    private static void runConsoleMenu(
            BookService bookService,
            UserService userService,
            LoanService loanService,
            FineService fineService,
            ReportService reportService
    ) {
        Scanner scanner = new Scanner(System.in);
        boolean running = true;

        while (running) {
            printMenu(fineService);
            System.out.print("Choose an option: ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1" -> handleAddBook(scanner, bookService);
                    case "2" -> bookService.getAllBooks().forEach(System.out::println);
                    case "3" -> handleSearchBook(scanner, bookService);
                    case "4" -> handleRegisterUser(scanner, userService);
                    case "5" -> userService.getAllUsers().forEach(u ->
                            System.out.println(u + " | " + u.getRolePrivilegesSummary()));
                    case "6" -> handleBorrowBook(scanner, loanService);
                    case "7" -> handleReturnBook(scanner, loanService);
                    case "8" -> loanService.getActiveLoans().forEach(System.out::println);
                    case "9" -> handleJoinWaitlist(scanner, loanService);
                    case "10" -> handleSwitchFineStrategy(scanner, fineService);
                    case "11" -> {
                        System.out.println("--- Most Borrowed ---");
                        reportService.getMostBorrowedBooks().forEach(System.out::println);
                        System.out.println("--- Overdue Loans ---");
                        reportService.getOverdueLoans(LocalDate.now()).forEach(System.out::println);
                    }
                    case "12" -> handleMemberHistory(scanner, userService, reportService);
                    case "0" -> {
                        running = false;
                        System.out.println("Exiting Smart Library Management System. Goodbye!");
                    }
                    default -> System.out.println("Invalid choice. Enter 0-12.");
                }
            } catch (LibraryException ex) {
                System.out.println("[Error] " + ex.getMessage());
            } catch (RuntimeException ex) {
                System.out.println("[Unexpected Error] " + ex.getMessage());
            }
        }
    }

    private static void printMenu(FineService fineService) {
        System.out.println("\n================ SMART LIBRARY SYSTEM ================");
        System.out.println("Active Fine Policy: " + fineService.getActiveStrategyName());
        System.out.println("1. Add Book                 7. Return Book");
        System.out.println("2. List All Books           8. View Active Loans");
        System.out.println("3. Search Books             9. Join Reservation Waitlist");
        System.out.println("4. Register User           10. Change Fine Strategy");
        System.out.println("5. List Users              11. Reports (Popular & Overdue)");
        System.out.println("6. Borrow Book             12. Member Loan History");
        System.out.println("0. Exit");
    }

    private static void handleAddBook(Scanner scanner, BookService bookService) {
        System.out.print("ISBN (10 or 13 digits): ");
        String isbn = scanner.nextLine();
        System.out.print("Title: ");
        String title = scanner.nextLine();
        System.out.print("Author: ");
        String author = scanner.nextLine();
        System.out.print("Category (FICTION, NON_FICTION, SCIENCE, TECHNOLOGY, HISTORY, BIOGRAPHY, PHILOSOPHY, CHILDREN): ");
        BookCategory category = BookCategory.fromString(scanner.nextLine());
        System.out.print("Total copies: ");
        int copies = parseInt(scanner.nextLine(), "totalCopies");

        Book added = bookService.addBook(BookFactory.builder()
                .isbn(isbn)
                .title(title)
                .author(author)
                .category(category)
                .totalCopies(copies)
                .build());
        System.out.println("Added: " + added);
    }

    private static void handleSearchBook(Scanner scanner, BookService bookService) {
        System.out.print("Search by (1=Title, 2=Author, 3=ISBN, 4=Category): ");
        String type = scanner.nextLine().trim();
        System.out.print("Query: ");
        String query = scanner.nextLine();

        SearchStrategy strategy = switch (type) {
            case "1" -> new TitleSearchStrategy();
            case "2" -> new AuthorSearchStrategy();
            case "3" -> new IsbnSearchStrategy();
            case "4" -> new CategorySearchStrategy();
            default -> throw new InvalidInputException("Invalid search option: " + type);
        };

        List<Book> results = bookService.searchBooks(strategy, query);
        if (results.isEmpty()) {
            System.out.println("No matching books found.");
        } else {
            results.forEach(System.out::println);
        }
    }

    private static void handleRegisterUser(Scanner scanner, UserService userService) {
        System.out.print("User ID: ");
        String id = scanner.nextLine();
        System.out.print("Name: ");
        String name = scanner.nextLine();
        System.out.print("Email: ");
        String email = scanner.nextLine();
        System.out.print("Role (MEMBER, LIBRARIAN, ADMIN): ");
        UserRole role = UserRole.fromString(scanner.nextLine());

        User registered = userService.registerUserByRole(id, name, email, role);
        System.out.println("Registered: " + registered);
    }

    private static void handleBorrowBook(Scanner scanner, LoanService loanService) {
        System.out.print("User ID: ");
        String userId = scanner.nextLine();
        System.out.print("Book ISBN: ");
        String isbn = scanner.nextLine();
        Loan loan = loanService.issueBook(userId, isbn, LocalDate.now());
        System.out.println("Issued loan: " + loan);
    }

    private static void handleReturnBook(Scanner scanner, LoanService loanService) {
        System.out.print("Loan ID: ");
        String loanId = scanner.nextLine();
        System.out.print("Days late (0 if returned today on time): ");
        int daysLate = parseInt(scanner.nextLine(), "daysLate");
        ValidationUtils.requireNonNegative(daysLate, "daysLate");
        Loan returned = loanService.returnBook(loanId, LocalDate.now().plusDays(daysLate));
        System.out.println("Returned loan: " + returned);
    }

    private static void handleJoinWaitlist(Scanner scanner, LoanService loanService) {
        System.out.print("Member ID: ");
        String userId = scanner.nextLine();
        System.out.print("Book ISBN: ");
        String isbn = scanner.nextLine();
        boolean added = loanService.joinReservationQueue(userId, isbn);
        System.out.println(added ? "Added to reservation queue." : "Already in reservation queue.");
    }

    private static void handleSwitchFineStrategy(Scanner scanner, FineService fineService) {
        System.out.print("Select strategy (1=Daily $1.50/day, 2=Flat $10.00, 3=No Fine): ");
        String opt = scanner.nextLine().trim();
        FineStrategy strategy = switch (opt) {
            case "1" -> new DailyFineStrategy(Money.ofUsd(1.50));
            case "2" -> new FlatFineStrategy(Money.ofUsd(10.00));
            case "3" -> new NoFineStrategy();
            default -> throw new InvalidInputException("Invalid fine strategy option: " + opt);
        };
        fineService.setFineStrategy(strategy);
        System.out.println("Updated fine strategy to: " + fineService.getActiveStrategyName());
    }

    private static void handleMemberHistory(Scanner scanner, UserService userService, ReportService reportService) {
        System.out.print("User ID: ");
        String userId = scanner.nextLine();
        List<Loan> history = reportService.getMemberHistory(userId, userService);
        if (history.isEmpty()) {
            System.out.println("No loans recorded for user " + userId);
        } else {
            history.forEach(System.out::println);
        }
    }

    private static int parseInt(String raw, String field) {
        try {
            return Integer.parseInt(ValidationUtils.requireNonBlank(raw, field));
        } catch (NumberFormatException ex) {
            throw new InvalidInputException(field + " must be a valid integer.", ex);
        }
    }
}

/* ==================== EXCEPTIONS ==================== */

class LibraryException extends RuntimeException {
    LibraryException(String message) {
        super(message);
    }

    LibraryException(String message, Throwable cause) {
        super(message, cause);
    }
}

class InvalidInputException extends LibraryException {
    InvalidInputException(String message) {
        super(message);
    }

    InvalidInputException(String message, Throwable cause) {
        super(message, cause);
    }
}

class BookNotFoundException extends LibraryException {
    BookNotFoundException(String message) {
        super(message);
    }
}

class BookNotAvailableException extends LibraryException {
    BookNotAvailableException(String message) {
        super(message);
    }
}

class MemberNotFoundException extends LibraryException {
    MemberNotFoundException(String message) {
        super(message);
    }
}

class LoanNotFoundException extends LibraryException {
    LoanNotFoundException(String message) {
        super(message);
    }
}

/* ==================== VALIDATION ==================== */

final class ValidationUtils {
    private ValidationUtils() {
    }

    static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidInputException(fieldName + " must not be null.");
        }
        return value;
    }

    static String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidInputException(fieldName + " must not be null or blank.");
        }
        return value.trim();
    }

    static int requireNonNegative(int value, String fieldName) {
        if (value < 0) {
            throw new InvalidInputException(fieldName + " must not be negative; got: " + value);
        }
        return value;
    }

    static int requirePositive(int value, String fieldName) {
        if (value <= 0) {
            throw new InvalidInputException(fieldName + " must be greater than zero; got: " + value);
        }
        return value;
    }
}

/* ==================== ENUMS & VALUE OBJECTS ==================== */

enum BookCategory {
    FICTION("Fiction"),
    NON_FICTION("Non-Fiction"),
    SCIENCE("Science"),
    TECHNOLOGY("Technology"),
    HISTORY("History"),
    BIOGRAPHY("Biography"),
    PHILOSOPHY("Philosophy"),
    CHILDREN("Children");

    private final String displayName;

    BookCategory(String displayName) {
        this.displayName = displayName;
    }

    String getDisplayName() {
        return displayName;
    }

    static BookCategory fromString(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            throw new InvalidInputException("Book category must not be blank.");
        }
        String normalized = rawInput.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        for (BookCategory category : values()) {
            if (category.name().equals(normalized) || category.displayName.equalsIgnoreCase(rawInput.trim())) {
                return category;
            }
        }
        throw new InvalidInputException("Unknown book category: '" + rawInput + "'.");
    }
}

enum LoanStatus {
    ACTIVE("Active"),
    RETURNED("Returned"),
    OVERDUE("Overdue");

    private final String label;

    LoanStatus(String label) {
        this.label = label;
    }

    String getLabel() {
        return label;
    }
}

enum UserRole {
    MEMBER("Member"),
    LIBRARIAN("Librarian"),
    ADMIN("Admin");

    private final String roleName;

    UserRole(String roleName) {
        this.roleName = roleName;
    }

    String getRoleName() {
        return roleName;
    }

    boolean isStaff() {
        return this == LIBRARIAN || this == ADMIN;
    }

    static UserRole fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidInputException("User role must not be blank.");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "MEMBER" -> MEMBER;
            case "LIBRARIAN" -> LIBRARIAN;
            case "ADMIN" -> ADMIN;
            default -> throw new InvalidInputException("Unknown user role: '" + raw + "'.");
        };
    }
}

record ISBN(String value) {
    private static final String ISBN_PATTERN = "^(?:\\d{9}[\\dX]|\\d{13})$";

    ISBN {
        Objects.requireNonNull(value, "ISBN must not be null.");
        String cleaned = value.replace("-", "").replace(" ", "").trim().toUpperCase(Locale.ROOT);
        if (!cleaned.matches(ISBN_PATTERN)) {
            throw new InvalidInputException("Invalid ISBN '" + value + "'.");
        }
        value = cleaned;
    }

    @Override
    public String toString() {
        return value;
    }
}

record Money(BigDecimal amount, Currency currency) implements Comparable<Money> {
    static final java.util.Currency DEFAULT_CURRENCY = java.util.Currency.getInstance(Locale.US);
    static final Money ZERO = new Money(BigDecimal.ZERO, DEFAULT_CURRENCY);

    Money {
        if (amount == null) {
            throw new InvalidInputException("Money amount must not be null.");
        }
        java.util.Currency resolvedCurrency = currency != null ? currency : DEFAULT_CURRENCY;
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidInputException("Money amount must not be negative.");
        }
        amount = scaled;
        currency = resolvedCurrency;
    }

    static Money ofUsd(double val) {
        return new Money(BigDecimal.valueOf(val), DEFAULT_CURRENCY);
    }

    Money multiply(int multiplier) {
        if (multiplier < 0) {
            throw new InvalidInputException("Multiplier must not be negative.");
        }
        return new Money(this.amount.multiply(BigDecimal.valueOf(multiplier)), this.currency);
    }

    @Override
    public int compareTo(Money other) {
        return this.amount.compareTo(other.amount);
    }

    @Override
    public String toString() {
        return "$" + amount.toPlainString();
    }
}

/* ==================== CORE INTERFACES & MODELS ==================== */

interface Searchable {
    boolean matchesQuery(String query);
}

interface Borrowable {
    boolean isAvailable();
    void borrowCopy();
    void returnCopy();
}

interface Notifiable {
    void receiveNotification(String message);
}

abstract class User implements Notifiable {
    private final String userId;
    private String name;
    private String email;
    private final UserRole role;
    private final List<String> notifications = new ArrayList<>();

    protected User(String userId, String name, String email, UserRole role) {
        this.userId = ValidationUtils.requireNonBlank(userId, "userId");
        this.role = ValidationUtils.requireNonNull(role, "role");
        setName(name);
        setEmail(email);
    }

    String getUserId() {
        return userId;
    }

    String getName() {
        return name;
    }

    final void setName(String name) {
        this.name = ValidationUtils.requireNonBlank(name, "name");
    }

    String getEmail() {
        return email;
    }

    final void setEmail(String email) {
        String trimmed = ValidationUtils.requireNonBlank(email, "email");
        if (!trimmed.contains("@") || trimmed.startsWith("@") || trimmed.endsWith("@")
                || !trimmed.substring(trimmed.indexOf('@')).contains(".")) {
            throw new InvalidInputException("Invalid email format: '" + email + "'.");
        }
        this.email = trimmed;
    }

    UserRole getRole() {
        return role;
    }

    List<String> getNotifications() {
        return Collections.unmodifiableList(notifications);
    }

    @Override
    public void receiveNotification(String message) {
        notifications.add(ValidationUtils.requireNonBlank(message, "message"));
    }

    abstract int getMaxBorrowLimit();
    abstract int getLoanDurationDays();
    abstract String getRolePrivilegesSummary();

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof User other)) {
            return false;
        }
        return Objects.equals(userId, other.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId);
    }

    @Override
    public String toString() {
        return String.format("%s [id=%s, name='%s', email='%s', role=%s]",
                getClass().getSimpleName(), userId, name, email, role);
    }
}

class Member extends User {
    Member(String userId, String name, String email) {
        super(userId, name, email, UserRole.MEMBER);
    }

    @Override
    int getMaxBorrowLimit() {
        return 5;
    }

    @Override
    int getLoanDurationDays() {
        return 14;
    }

    @Override
    String getRolePrivilegesSummary() {
        return "Borrow up to 5 books for 14 days, join waitlists, receive notifications";
    }
}

class Librarian extends User {
    Librarian(String userId, String name, String email) {
        super(userId, name, email, UserRole.LIBRARIAN);
    }

    @Override
    int getMaxBorrowLimit() {
        return 10;
    }

    @Override
    int getLoanDurationDays() {
        return 30;
    }

    @Override
    String getRolePrivilegesSummary() {
        return "Manage catalog/loans, borrow up to 10 books for 30 days, staff fine exemption";
    }
}

class Admin extends User {
    Admin(String userId, String name, String email) {
        super(userId, name, email, UserRole.ADMIN);
    }

    @Override
    int getMaxBorrowLimit() {
        return 15;
    }

    @Override
    int getLoanDurationDays() {
        return 30;
    }

    @Override
    String getRolePrivilegesSummary() {
        return "Full system access, borrow up to 15 books for 30 days, staff fine exemption";
    }
}

class Book implements Borrowable, Searchable {
    private final ISBN isbn;
    private String title;
    private String author;
    private BookCategory category;
    private int totalCopies;
    private int availableCopies;
    private final Queue<String> reservationQueue = new LinkedList<>();

    Book(ISBN isbn, String title, String author, BookCategory category, int totalCopies, int availableCopies) {
        this.isbn = ValidationUtils.requireNonNull(isbn, "isbn");
        this.totalCopies = ValidationUtils.requirePositive(totalCopies, "totalCopies");
        ValidationUtils.requireNonNegative(availableCopies, "availableCopies");
        if (availableCopies > this.totalCopies) {
            throw new InvalidInputException("availableCopies cannot exceed totalCopies.");
        }
        this.availableCopies = availableCopies;
        setTitle(title);
        setAuthor(author);
        setCategory(category);
    }

    ISBN getIsbn() {
        return isbn;
    }

    String getTitle() {
        return title;
    }

    final void setTitle(String title) {
        this.title = ValidationUtils.requireNonBlank(title, "title");
    }

    String getAuthor() {
        return author;
    }

    final void setAuthor(String author) {
        this.author = ValidationUtils.requireNonBlank(author, "author");
    }

    BookCategory getCategory() {
        return category;
    }

    final void setCategory(BookCategory category) {
        this.category = ValidationUtils.requireNonNull(category, "category");
    }

    int getTotalCopies() {
        return totalCopies;
    }

    synchronized int getAvailableCopies() {
        return availableCopies;
    }

    synchronized boolean enqueueReservation(String memberId) {
        String validId = ValidationUtils.requireNonBlank(memberId, "memberId");
        if (reservationQueue.contains(validId)) {
            return false;
        }
        return reservationQueue.add(validId);
    }

    synchronized String pollNextReservation() {
        return reservationQueue.poll();
    }

    synchronized boolean hasReservations() {
        return !reservationQueue.isEmpty();
    }

    @Override
    public synchronized boolean isAvailable() {
        return availableCopies > 0;
    }

    @Override
    public synchronized void borrowCopy() {
        if (availableCopies <= 0) {
            throw new BookNotAvailableException("No copies available for '" + title + "'.");
        }
        availableCopies--;
    }

    @Override
    public synchronized void returnCopy() {
        if (availableCopies >= totalCopies) {
            throw new InvalidInputException("Available copies cannot exceed total copies.");
        }
        availableCopies++;
    }

    @Override
    public boolean matchesQuery(String query) {
        if (query == null || query.isBlank()) {
            return false;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        return title.toLowerCase(Locale.ROOT).contains(q)
                || author.toLowerCase(Locale.ROOT).contains(q)
                || isbn.value().toLowerCase(Locale.ROOT).contains(q)
                || category.getDisplayName().toLowerCase(Locale.ROOT).contains(q);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Book other)) {
            return false;
        }
        return Objects.equals(isbn, other.isbn);
    }

    @Override
    public int hashCode() {
        return Objects.hash(isbn);
    }

    @Override
    public String toString() {
        return String.format("Book [isbn=%s, title='%s', author='%s', category=%s, available=%d/%d, waitlist=%d]",
                isbn, title, author, category.getDisplayName(), availableCopies, totalCopies, reservationQueue.size());
    }
}

class Loan {
    private final String loanId;
    private final String userId;
    private final ISBN isbn;
    private final LocalDate borrowDate;
    private final LocalDate dueDate;
    private LocalDate returnDate;
    private LoanStatus status;
    private Money fineAccrued;

    Loan(String loanId, String userId, ISBN isbn, LocalDate borrowDate, LocalDate dueDate) {
        this.loanId = ValidationUtils.requireNonBlank(loanId, "loanId");
        this.userId = ValidationUtils.requireNonBlank(userId, "userId");
        this.isbn = ValidationUtils.requireNonNull(isbn, "isbn");
        this.borrowDate = ValidationUtils.requireNonNull(borrowDate, "borrowDate");
        this.dueDate = ValidationUtils.requireNonNull(dueDate, "dueDate");
        if (this.dueDate.isBefore(this.borrowDate)) {
            throw new InvalidInputException("dueDate cannot be before borrowDate.");
        }
        this.status = LoanStatus.ACTIVE;
        this.fineAccrued = Money.ZERO;
    }

    String getLoanId() {
        return loanId;
    }

    String getUserId() {
        return userId;
    }

    ISBN getIsbn() {
        return isbn;
    }

    LocalDate getBorrowDate() {
        return borrowDate;
    }

    LocalDate getDueDate() {
        return dueDate;
    }

    LocalDate getReturnDate() {
        return returnDate;
    }

    LoanStatus getStatus() {
        return status;
    }

    Money getFineAccrued() {
        return fineAccrued;
    }

    synchronized void markReturned(LocalDate actualReturnDate, Money fine) {
        ValidationUtils.requireNonNull(actualReturnDate, "actualReturnDate");
        ValidationUtils.requireNonNull(fine, "fine");
        if (this.status == LoanStatus.RETURNED) {
            throw new InvalidInputException("Loan '" + loanId + "' is already returned.");
        }
        if (actualReturnDate.isBefore(this.borrowDate)) {
            throw new InvalidInputException("returnDate cannot be before borrowDate.");
        }
        this.returnDate = actualReturnDate;
        this.fineAccrued = fine;
        this.status = LoanStatus.RETURNED;
    }

    synchronized void refreshOverdueStatus(LocalDate referenceDate) {
        if (this.status != LoanStatus.RETURNED && referenceDate.isAfter(this.dueDate)) {
            this.status = LoanStatus.OVERDUE;
        }
    }

    synchronized long calculateOverdueDays(LocalDate referenceDate) {
        LocalDate end = (this.returnDate != null) ? this.returnDate : referenceDate;
        if (!end.isAfter(this.dueDate)) {
            return 0L;
        }
        return ChronoUnit.DAYS.between(this.dueDate, end);
    }

    synchronized boolean isOpen() {
        return this.status != LoanStatus.RETURNED;
    }

    @Override
    public String toString() {
        return String.format("Loan [id=%s, user=%s, isbn=%s, borrowed=%s, due=%s, returned=%s, status=%s, fine=%s]",
                loanId, userId, isbn, borrowDate, dueDate, returnDate, status, fineAccrued);
    }
}

/* ==================== PATTERNS: FACTORY, BUILDER, OBSERVER, SINGLETON ==================== */

final class BookFactory {
    private BookFactory() {
    }

    static BookBuilder builder() {
        return new BookBuilder();
    }

    static final class BookBuilder {
        private ISBN isbn;
        private String title;
        private String author;
        private BookCategory category;
        private int totalCopies = 1;
        private Integer availableCopies;

        BookBuilder isbn(String rawIsbn) {
            this.isbn = new ISBN(rawIsbn);
            return this;
        }

        BookBuilder title(String title) {
            this.title = title;
            return this;
        }

        BookBuilder author(String author) {
            this.author = author;
            return this;
        }

        BookBuilder category(BookCategory category) {
            this.category = category;
            return this;
        }

        BookBuilder totalCopies(int totalCopies) {
            this.totalCopies = totalCopies;
            return this;
        }

        BookBuilder availableCopies(int availableCopies) {
            this.availableCopies = availableCopies;
            return this;
        }

        Book build() {
            int avail = (availableCopies != null) ? availableCopies : totalCopies;
            return new Book(isbn, title, author, category, totalCopies, avail);
        }
    }
}

interface LibraryObserver {
    void onReservationAvailable(User nextUser, Book book);
}

interface LoanEventSubject {
    void registerObserver(LibraryObserver observer);
    void notifyReservationAvailable(User nextUser, Book book);
}

final class LibraryRepository {
    private static volatile LibraryRepository instance;
    private final ConcurrentHashMap<ISBN, Book> books = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, User> users = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Loan> loans = new ConcurrentHashMap<>();

    private LibraryRepository() {
    }

    static LibraryRepository getInstance() {
        LibraryRepository current = instance;
        if (current == null) {
            synchronized (LibraryRepository.class) {
                current = instance;
                if (current == null) {
                    current = new LibraryRepository();
                    instance = current;
                }
            }
        }
        return current;
    }

    void saveBook(Book book) {
        books.put(book.getIsbn(), ValidationUtils.requireNonNull(book, "book"));
    }

    Optional<Book> findBookByIsbn(ISBN isbn) {
        return isbn == null ? Optional.empty() : Optional.ofNullable(books.get(isbn));
    }

    List<Book> findAllBooks() {
        return new ArrayList<>(books.values());
    }

    void saveUser(User user) {
        users.put(user.getUserId(), ValidationUtils.requireNonNull(user, "user"));
    }

    Optional<User> findUserById(String userId) {
        return (userId == null || userId.isBlank()) ? Optional.empty() : Optional.ofNullable(users.get(userId.trim()));
    }

    List<User> findAllUsers() {
        return new ArrayList<>(users.values());
    }

    void saveLoan(Loan loan) {
        loans.put(loan.getLoanId(), ValidationUtils.requireNonNull(loan, "loan"));
    }

    Optional<Loan> findLoanById(String loanId) {
        return (loanId == null || loanId.isBlank()) ? Optional.empty() : Optional.ofNullable(loans.get(loanId.trim()));
    }

    List<Loan> findAllLoans() {
        return new ArrayList<>(loans.values());
    }
}

/* ==================== STRATEGIES ==================== */

interface FineStrategy {
    Money calculateFine(Loan loan, User borrower, LocalDate referenceDate);
    String getStrategyName();
}

class DailyFineStrategy implements FineStrategy {
    private final Money dailyRate;

    DailyFineStrategy(Money dailyRate) {
        this.dailyRate = ValidationUtils.requireNonNull(dailyRate, "dailyRate");
    }

    @Override
    public Money calculateFine(Loan loan, User borrower, LocalDate referenceDate) {
        if (borrower.getRole().isStaff()) {
            return Money.ZERO;
        }
        long overdueDays = loan.calculateOverdueDays(referenceDate);
        return overdueDays <= 0 ? Money.ZERO : dailyRate.multiply(Math.toIntExact(overdueDays));
    }

    @Override
    public String getStrategyName() {
        return "Daily Fine (" + dailyRate + "/day, staff exempt)";
    }
}

class FlatFineStrategy implements FineStrategy {
    private final Money flatFee;

    FlatFineStrategy(Money flatFee) {
        this.flatFee = ValidationUtils.requireNonNull(flatFee, "flatFee");
    }

    @Override
    public Money calculateFine(Loan loan, User borrower, LocalDate referenceDate) {
        if (borrower.getRole().isStaff()) {
            return Money.ZERO;
        }
        return loan.calculateOverdueDays(referenceDate) > 0 ? flatFee : Money.ZERO;
    }

    @Override
    public String getStrategyName() {
        return "Flat Fine (" + flatFee + " once overdue, staff exempt)";
    }
}

class NoFineStrategy implements FineStrategy {
    @Override
    public Money calculateFine(Loan loan, User borrower, LocalDate referenceDate) {
        return Money.ZERO;
    }

    @Override
    public String getStrategyName() {
        return "No Fine ($0.00)";
    }
}

interface SearchStrategy {
    List<Book> search(List<Book> books, String query);
}

class TitleSearchStrategy implements SearchStrategy {
    @Override
    public List<Book> search(List<Book> books, String query) {
        String q = ValidationUtils.requireNonBlank(query, "query").toLowerCase(Locale.ROOT);
        return books.stream().filter(b -> b.getTitle().toLowerCase(Locale.ROOT).contains(q)).toList();
    }
}

class AuthorSearchStrategy implements SearchStrategy {
    @Override
    public List<Book> search(List<Book> books, String query) {
        String q = ValidationUtils.requireNonBlank(query, "query").toLowerCase(Locale.ROOT);
        return books.stream().filter(b -> b.getAuthor().toLowerCase(Locale.ROOT).contains(q)).toList();
    }
}

class IsbnSearchStrategy implements SearchStrategy {
    @Override
    public List<Book> search(List<Book> books, String query) {
        String q = ValidationUtils.requireNonBlank(query, "query").replace("-", "").toUpperCase(Locale.ROOT);
        return books.stream().filter(b -> b.getIsbn().value().contains(q)).toList();
    }
}

class CategorySearchStrategy implements SearchStrategy {
    @Override
    public List<Book> search(List<Book> books, String query) {
        BookCategory cat = BookCategory.fromString(query);
        return books.stream().filter(b -> b.getCategory() == cat).toList();
    }
}

interface NotificationChannel {
    void send(User recipient, String message);
}

class ConsoleNotificationChannel implements NotificationChannel {
    @Override
    public void send(User recipient, String message) {
        System.out.printf("[ALERT -> %s] %s%n", recipient.getName(), message);
    }
}

/* ==================== SERVICES ==================== */

class NotificationService implements LoanEventSubject {
    private final NotificationChannel channel;
    private final CopyOnWriteArrayList<LibraryObserver> observers = new CopyOnWriteArrayList<>();

    NotificationService(NotificationChannel channel) {
        this.channel = ValidationUtils.requireNonNull(channel, "channel");
    }

    @Override
    public void registerObserver(LibraryObserver observer) {
        observers.addIfAbsent(ValidationUtils.requireNonNull(observer, "observer"));
    }

    @Override
    public void notifyReservationAvailable(User nextUser, Book book) {
        String msg = "Reserved book '" + book.getTitle() + "' is now available.";
        nextUser.receiveNotification(msg);
        channel.send(nextUser, msg);
        for (LibraryObserver obs : observers) {
            obs.onReservationAvailable(nextUser, book);
        }
    }
}

class UserService {
    private final LibraryRepository repository;

    UserService(LibraryRepository repository) {
        this.repository = ValidationUtils.requireNonNull(repository, "repository");
    }

    User registerUser(User user) {
        ValidationUtils.requireNonNull(user, "user");
        if (repository.findUserById(user.getUserId()).isPresent()) {
            throw new InvalidInputException("User ID already exists: " + user.getUserId());
        }
        repository.saveUser(user);
        return user;
    }

    User registerUserByRole(String id, String name, String email, UserRole role) {
        User user = switch (ValidationUtils.requireNonNull(role, "role")) {
            case MEMBER -> new Member(id, name, email);
            case LIBRARIAN -> new Librarian(id, name, email);
            case ADMIN -> new Admin(id, name, email);
        };
        return registerUser(user);
    }

    User requireUserById(String userId) {
        String validId = ValidationUtils.requireNonBlank(userId, "userId");
        return repository.findUserById(validId)
                .orElseThrow(() -> new MemberNotFoundException("User not found: " + validId));
    }

    List<User> getAllUsers() {
        return repository.findAllUsers();
    }
}

class BookService {
    private final LibraryRepository repository;

    BookService(LibraryRepository repository) {
        this.repository = ValidationUtils.requireNonNull(repository, "repository");
    }

    Book addBook(Book book) {
        ValidationUtils.requireNonNull(book, "book");
        if (repository.findBookByIsbn(book.getIsbn()).isPresent()) {
            throw new InvalidInputException("Book already exists with ISBN: " + book.getIsbn());
        }
        repository.saveBook(book);
        return book;
    }

    List<Book> getAllBooks() {
        return repository.findAllBooks();
    }

    List<Book> searchBooks(SearchStrategy strategy, String query) {
        return ValidationUtils.requireNonNull(strategy, "strategy").search(repository.findAllBooks(), query);
    }
}

class FineService {
    private FineStrategy strategy;

    FineService(FineStrategy strategy) {
        setFineStrategy(strategy);
    }

    synchronized void setFineStrategy(FineStrategy strategy) {
        this.strategy = ValidationUtils.requireNonNull(strategy, "strategy");
    }

    synchronized String getActiveStrategyName() {
        return strategy.getStrategyName();
    }

    synchronized Money calculateFine(Loan loan, User borrower, LocalDate referenceDate) {
        return strategy.calculateFine(
                ValidationUtils.requireNonNull(loan, "loan"),
                ValidationUtils.requireNonNull(borrower, "borrower"),
                ValidationUtils.requireNonNull(referenceDate, "referenceDate")
        );
    }
}

class LoanService {
    private final LibraryRepository repository;
    private final UserService userService;
    private final FineService fineService;
    private final NotificationService notificationService;
    private int loanCounter = 1;

    LoanService(
            LibraryRepository repository,
            UserService userService,
            FineService fineService,
            NotificationService notificationService
    ) {
        this.repository = ValidationUtils.requireNonNull(repository, "repository");
        this.userService = ValidationUtils.requireNonNull(userService, "userService");
        this.fineService = ValidationUtils.requireNonNull(fineService, "fineService");
        this.notificationService = ValidationUtils.requireNonNull(notificationService, "notificationService");
    }

    synchronized Loan issueBook(String userId, String rawIsbn, LocalDate borrowDate) {
        User user = userService.requireUserById(userId);
        ISBN isbn = new ISBN(rawIsbn);
        Book book = repository.findBookByIsbn(isbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found for ISBN: " + isbn));

        long activeCount = repository.findAllLoans().stream()
                .filter(l -> l.getUserId().equals(user.getUserId()) && l.isOpen())
                .count();
        if (activeCount >= user.getMaxBorrowLimit()) {
            throw new InvalidInputException("User reached borrow limit of " + user.getMaxBorrowLimit());
        }

        book.borrowCopy();
        String loanId = String.format("LN-%04d", loanCounter++);
        Loan loan = new Loan(loanId, user.getUserId(), isbn, borrowDate, borrowDate.plusDays(user.getLoanDurationDays()));
        repository.saveLoan(loan);
        return loan;
    }

    synchronized Loan returnBook(String loanId, LocalDate returnDate) {
        String validId = ValidationUtils.requireNonBlank(loanId, "loanId");
        Loan loan = repository.findLoanById(validId)
                .orElseThrow(() -> new LoanNotFoundException("Loan not found: " + validId));
        User borrower = userService.requireUserById(loan.getUserId());
        Book book = repository.findBookByIsbn(loan.getIsbn())
                .orElseThrow(() -> new BookNotFoundException("Book not found for ISBN: " + loan.getIsbn()));

        loan.refreshOverdueStatus(returnDate);
        Money fine = fineService.calculateFine(loan, borrower, returnDate);
        loan.markReturned(returnDate, fine);
        book.returnCopy();

        if (book.hasReservations()) {
            String nextUserId = book.pollNextReservation();
            book.borrowCopy(); // Hold copy for next waitlisted member
            userService.requireUserById(nextUserId);
            repository.findUserById(nextUserId).ifPresent(nextUser ->
                    notificationService.notifyReservationAvailable(nextUser, book));
        }

        return loan;
    }

    synchronized boolean joinReservationQueue(String userId, String rawIsbn) {
        User user = userService.requireUserById(userId);
        ISBN isbn = new ISBN(rawIsbn);
        Book book = repository.findBookByIsbn(isbn)
                .orElseThrow(() -> new BookNotFoundException("Book not found for ISBN: " + isbn));
        if (book.isAvailable()) {
            throw new InvalidInputException("Book is currently available; borrow it directly instead.");
        }
        return book.enqueueReservation(user.getUserId());
    }

    List<Loan> getActiveLoans() {
        return repository.findAllLoans().stream().filter(Loan::isOpen).toList();
    }
}

class ReportService {
    private final LibraryRepository repository;
    private final FineService fineService;

    ReportService(LibraryRepository repository, FineService fineService) {
        this.repository = ValidationUtils.requireNonNull(repository, "repository");
        this.fineService = ValidationUtils.requireNonNull(fineService, "fineService");
    }

    List<String> getMostBorrowedBooks() {
        Map<ISBN, Long> counts = new HashMap<>();
        for (Loan loan : repository.findAllLoans()) {
            counts.merge(loan.getIsbn(), 1L, Long::sum);
        }
        return counts.entrySet().stream()
                .sorted(Map.Entry.<ISBN, Long>comparingByValue(Comparator.reverseOrder()))
                .map(entry -> {
                    String title = repository.findBookByIsbn(entry.getKey())
                            .map(Book::getTitle)
                            .orElse("Unknown Title");
                    return title + " (" + entry.getKey() + ") - " + entry.getValue() + " loan(s)";
                })
                .collect(Collectors.toList());
    }

    List<Loan> getOverdueLoans(LocalDate referenceDate) {
        return repository.findAllLoans().stream()
                .filter(Loan::isOpen)
                .peek(l -> l.refreshOverdueStatus(referenceDate))
                .filter(l -> l.calculateOverdueDays(referenceDate) > 0)
                .toList();
    }

    List<Loan> getMemberHistory(String userId, UserService userService) {
        User user = userService.requireUserById(userId);
        return repository.findAllLoans().stream()
                .filter(l -> l.getUserId().equals(user.getUserId()))
                .toList();
    }
}