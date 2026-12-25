package dev.billchat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The four details after checking. A null field means "not found". */
public record BillDetails(String biller, BigDecimal amount, LocalDate billDate, LocalDate dueDate) {
}
