package library;
import java.time.LocalDate;
public final class DatePolicyTest {
    public static void main(String[] args) {
        var settings=BorrowManager.createDatePicker().getSettings();
        if(settings.isDateAllowed(LocalDate.now().minusDays(1)) || !settings.isDateAllowed(LocalDate.now()) || !settings.isDateAllowed(LocalDate.now().plusDays(14))) throw new AssertionError("Date picker range invalid");
        System.out.println("Borrow date picker rejects past dates and permits valid dates");
    }
}
