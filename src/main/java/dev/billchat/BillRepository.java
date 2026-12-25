package dev.billchat;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class BillRepository {

    private final JdbcClient jdbc;

    public BillRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Bill save(String fileName, BillDetails details) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("insert into bill (file_name, biller, amount, bill_date, due_date) values (?, ?, ?, ?, ?)")
                .params(fileName, details.biller(), details.amount(), details.billDate(), details.dueDate())
                .update(key, "id");
        return new Bill(key.getKeyAs(Long.class), fileName, details);
    }

    public List<Bill> findAll() {
        return jdbc.sql("select * from bill order by id").query(BillRepository::toBill).list();
    }

    private static Bill toBill(ResultSet row, int rowNumber) throws SQLException {
        return new Bill(row.getLong("id"), row.getString("file_name"), new BillDetails(
                row.getString("biller"), row.getBigDecimal("amount"),
                row.getObject("bill_date", LocalDate.class), row.getObject("due_date", LocalDate.class)));
    }
}
