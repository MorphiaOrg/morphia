package dev.morphia.test.mapping;

import java.math.BigDecimal;
import java.util.List;

import com.mongodb.client.MongoCollection;

import dev.morphia.annotations.Entity;
import dev.morphia.annotations.Id;
import dev.morphia.test.TestBase;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class TestCommonTypes extends TestBase {
    @Test
    public void testBigDecimal() {
        Money money = new Money();
        money.amount = new BigDecimal("123456.7890");

        getDs().save(money);
        assertNotNull(getDs().find(Money.class).first());

        MongoCollection<Document> collection = getDs()
                .getCollection(Money.class)
                .withDocumentClass(Document.class);
        Document document = new Document("_id", new ObjectId())
                .append("_t", Money.class.getName())
                .append("amount", "123456.7890");
        collection.insertOne(document);

        List<Money> monies = getDs().find(Money.class).iterator().toList();

        assertEquals(monies.get(1).amount, monies.get(0).amount);
    }

    @Entity
    private static class Money {
        @Id
        private ObjectId id;
        private BigDecimal amount;
    }
}
