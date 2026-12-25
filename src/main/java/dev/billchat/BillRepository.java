package dev.billchat;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class BillRepository {

    private final JdbcClient jdbc;

    public BillRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Stores the details and the searchable text together, or neither if one of them fails. */
    @Transactional
    public Bill save(String fileName, BillDetails details, List<Chunk> chunks) {
        GeneratedKeyHolder key = new GeneratedKeyHolder();
        jdbc.sql("insert into bill (file_name, biller, amount, bill_date, due_date) values (?, ?, ?, ?, ?)")
                .params(fileName, details.biller(), details.amount(), details.billDate(), details.dueDate())
                .update(key, "id");
        long id = key.getKeyAs(Long.class);
        for (Chunk chunk : chunks) {
            jdbc.sql("insert into chunk (bill_id, position, text, embedding) values (?, ?, ?, ?)")
                    .params(id, chunk.position(), chunk.text(), boxed(chunk.embedding()))
                    .update();
        }
        return new Bill(id, fileName, details);
    }

    public List<Bill> findAll() {
        return jdbc.sql("select * from bill order by id").query(BillRepository::toBill).list();
    }

    /** Removes a bill, and with it every piece of its text. False when there is no such bill. */
    public boolean delete(long id) {
        // schema.sql says "on delete cascade", so the database deletes the bill's rows in the chunk table as well.
        return jdbc.sql("delete from bill where id = ?").param(id).update() > 0;
    }

    public List<Chunk> chunksOf(long billId) {
        return jdbc.sql("select * from chunk where bill_id = ? order by position")
                .param(billId).query(BillRepository::toChunk).list();
    }

    private static Chunk toChunk(ResultSet row, int rowNumber) throws SQLException {
        Object[] numbers = (Object[]) row.getArray("embedding").getArray();
        float[] embedding = new float[numbers.length];
        for (int i = 0; i < numbers.length; i++) {
            embedding[i] = (Float) numbers[i];
        }
        return new Chunk(row.getInt("position"), row.getString("text"), embedding);
    }

    /** The database driver takes an array of objects, not of plain floats. */
    private static Float[] boxed(float[] numbers) {
        Float[] boxed = new Float[numbers.length];
        for (int i = 0; i < numbers.length; i++) {
            boxed[i] = numbers[i];
        }
        return boxed;
    }

    private static Bill toBill(ResultSet row, int rowNumber) throws SQLException {
        return new Bill(row.getLong("id"), row.getString("file_name"), new BillDetails(
                row.getString("biller"), row.getBigDecimal("amount"),
                row.getObject("bill_date", LocalDate.class), row.getObject("due_date", LocalDate.class)));
    }
}
