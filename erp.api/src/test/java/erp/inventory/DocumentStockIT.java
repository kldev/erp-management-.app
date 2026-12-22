package erp.inventory;

import static erp.catalog.CatalogRows.SYSTEM;
import static erp.catalog.CatalogRows.addCategory;
import static erp.catalog.CatalogRows.addProduct;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import erp.inventory.DocumentStock.Document;
import erp.inventory.DocumentStock.DocumentType;
import erp.inventory.DocumentStock.Line;
import erp.inventory.NotEnoughStockException.Shortage;
import erp.shared.application.Actor;
import erp.shared.application.WriteSession;
import erp.testing.Concurrently;
import erp.testing.DatabaseSupport;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;

/** Goods that move because of a document, the way other modules move them. */
class DocumentStockIT extends DatabaseSupport {

    record Movement(
            String type,
            int change,
            int quantityAfter,
            String documentType,
            UUID documentId,
            String documentNumber,
            UUID createdBy) {}

    @Autowired WriteSession writeSession;
    @Autowired DocumentStock stock;

    private UUID lamp;
    private UUID chair;

    @BeforeEach
    void products() {
        var category = addCategory("Biuro");
        lamp = addProduct("LMP-001", "Lampa", category);
        chair = addProduct("KRZ-001", "Krzesło", category);
    }

    @Test
    void anIssueTakesEveryLineAndSaysWhy() {
        fill(lamp, 100);
        fill(chair, 5);
        var document = document(1);

        issue(document, new Line(chair, 5), new Line(lamp, 30));

        assertThat(quantities()).isEqualTo(Map.of(lamp, 70, chair, 0));
        assertThat(movements(lamp)).containsExactly(movement("issue", -30, 70, document));
        assertThat(movements(chair)).containsExactly(movement("issue", -5, 0, document));
    }

    @Test
    void oneMissingProductLeavesEverythingAsItWas() {
        fill(lamp, 100);
        fill(chair, 5);

        assertNotEnough(new Line(lamp, 30), new Line(chair, 6));

        assertThat(quantities()).isEqualTo(Map.of(lamp, 100, chair, 5));
        assertThat(movements(lamp)).isEmpty();
        assertThat(movements(chair)).isEmpty();
    }

    @Test
    void aProductThatWasNeverInStockIsMissingToo() {
        fill(lamp, 100);

        assertNotEnough(new Line(lamp, 1), new Line(chair, 1));

        assertThat(quantities()).isEqualTo(Map.of(lamp, 100, chair, 0));
    }

    @Test
    void theDatabaseNamesEveryMissingProduct() {
        fill(lamp, 2);
        var enough = addProduct("BIU-001", "Biurko", addCategory("Meble"));
        fill(enough, 10);

        assertThatThrownBy(() ->
                        ADMIN.sql("call app.stock_issue('order', ?, 'SO-2026-00001', ?, ?, ?)")
                                .params(
                                        UUID.randomUUID(),
                                        new UUID[] {
                                            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID()
                                        },
                                        new UUID[] {lamp, enough, chair},
                                        new Integer[] {5, 10, 1})
                                .update())
                .rootCause()
                .isInstanceOfSatisfying(
                        PSQLException.class,
                        refused -> {
                            assertThat(refused.getSQLState()).isEqualTo("ER003");
                            assertThat(refused.getServerErrorMessage().getDetail())
                                    .contains(shortage(lamp, 5, 2), shortage(chair, 1, 0))
                                    .doesNotContain(enough.toString());
                        });
    }

    @Test
    void returnedGoodsAreBackInStock() {
        fill(lamp, 100);
        fill(chair, 5);
        var document = document(1);
        issue(document, new Line(lamp, 30), new Line(chair, 5));

        takeBack(document, new Line(lamp, 30), new Line(chair, 5));

        assertThat(quantities()).isEqualTo(Map.of(lamp, 100, chair, 5));
        assertThat(movements(lamp))
                .containsExactly(
                        movement("issue", -30, 70, document),
                        movement("return", 30, 100, document));
    }

    @Test
    void goodsOfADocumentComeBackOnlyOnce() {
        fill(lamp, 100);
        var document = document(1);
        issue(document, new Line(lamp, 30));
        takeBack(document, new Line(lamp, 30));

        assertThatThrownBy(() -> takeBack(document, new Line(lamp, 30)))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_stock_movement_document");

        assertThat(quantities()).containsEntry(lamp, 100);
    }

    @Test
    void goodsThatNeverLeftCannotComeBack() {
        assertThatThrownBy(() -> takeBack(document(1), new Line(lamp, 1)))
                .hasMessageContaining("returns goods that never left");

        assertThat(movements(lamp)).isEmpty();
    }

    @Test
    void aReceiptAddsToTheStockAndStartsItWhenThereIsNone() {
        fill(lamp, 7);
        var document = purchase(1);

        receive(document, new Line(lamp, 100), new Line(chair, 5));

        assertThat(quantities()).isEqualTo(Map.of(lamp, 107, chair, 5));
        assertThat(movements(lamp)).containsExactly(movement("receipt", 100, 107, document));
        assertThat(movements(chair)).containsExactly(movement("receipt", 5, 5, document));
    }

    @Test
    void goodsOfAPurchaseComeOnlyOnce() {
        var document = purchase(1);
        receive(document, new Line(lamp, 100));

        assertThatThrownBy(() -> receive(document, new Line(chair, 1), new Line(lamp, 100)))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("ux_stock_movement_document");

        // The whole receipt is undone, also the line that was new.
        assertThat(quantities()).isEqualTo(Map.of(lamp, 100, chair, 0));
        assertThat(movements(chair)).isEmpty();
    }

    @Test
    void aRepeatedProductIsNotReceived() {
        assertThatThrownBy(() -> receive(purchase(1), new Line(lamp, 1), new Line(lamp, 2)))
                .isInstanceOf(DataAccessException.class);

        assertThat(quantities()).containsEntry(lamp, 0);
    }

    /** Some of the products have no stock yet, so there is nothing to lock before it is added. */
    @RepeatedTest(5)
    void receiptsAndIssuesOfTheSameProductsDoNotBlockEachOther() throws Exception {
        fill(lamp, 1000);
        fill(chair, 1000);
        var category = addCategory("Nowe");
        var received = new ArrayList<>(List.of(new Line(lamp, 2), new Line(chair, 2)));
        IntStream.range(0, 20)
                .mapToObj(i -> new Line(addProduct("NEW-" + i, "Nowy", category), 2))
                .forEach(received::add);

        var calls = new ArrayList<Callable<Void>>();
        for (var i = 0; i < 20; i++) {
            var purchase = purchase(i);
            var order = document(i);
            var forward = i % 2 == 0;
            calls.add(() -> {
                receive(purchase, (forward ? received : received.reversed()).toArray(Line[]::new));
                return null;
            });
            calls.add(() -> {
                var lines = List.of(new Line(lamp, 1), new Line(chair, 1));
                issue(order, (forward ? lines.reversed() : lines).toArray(Line[]::new));
                return null;
            });
        }
        Concurrently.run(calls);

        assertThat(quantities()).isEqualTo(Map.of(lamp, 1020, chair, 1020));
        for (var line : received.subList(2, received.size())) {
            assertThat(movements(line.productId()))
                    .extracting(Movement::quantityAfter)
                    .containsExactlyElementsOf(
                            IntStream.rangeClosed(1, 20).map(n -> 2 * n).boxed().toList());
        }
    }

    /** Half of them take the goods and half bring them back, each time in another order. */
    @RepeatedTest(5)
    void documentsWithTheSameProductsDoNotBlockEachOther() throws Exception {
        fill(lamp, 1000);
        fill(chair, 1000);
        var lines = List.of(new Line(lamp, 1), new Line(chair, 1));
        IntStream.range(0, 20).forEach(i -> issue(document(i), lines.toArray(Line[]::new)));

        var calls = new ArrayList<Callable<Void>>();
        for (var i = 0; i < 20; i++) {
            var returned = document(i);
            var issued = document(100 + i);
            var mixed = new ArrayList<>(lines);
            if (i % 2 == 0) {
                Collections.reverse(mixed);
            }
            calls.add(() -> {
                takeBack(returned, mixed.toArray(Line[]::new));
                return null;
            });
            calls.add(() -> {
                issue(issued, mixed.reversed().toArray(Line[]::new));
                return null;
            });
        }
        Concurrently.run(calls);

        assertThat(quantities()).isEqualTo(Map.of(lamp, 980, chair, 980));
        for (var product : List.of(lamp, chair)) {
            assertThat(movements(product))
                    .extracting(Movement::quantityAfter)
                    .hasSize(60)
                    .endsWith(980);
        }
    }

    private void issue(Document document, Line... lines) {
        asSystem(() -> stock.issue(document, List.of(lines)));
    }

    private void receive(Document document, Line... lines) {
        asSystem(() -> stock.receive(document, List.of(lines)));
    }

    private void takeBack(Document document, Line... lines) {
        asSystem(() -> stock.takeBack(document, List.of(lines)));
    }

    private void asSystem(Runnable work) {
        Actor.callAs(
                new Actor(SYSTEM, Set.of()),
                () ->
                        writeSession.execute(() -> {
                            work.run();
                            return true;
                        }));
    }

    private void assertNotEnough(Line... lines) {
        var refused =
                catchThrowableOfType(
                        NotEnoughStockException.class, () -> issue(document(1), lines));
        assertThat(refused.refusal().code()).isEqualTo("stock.not_enough");
        // In both cases only the chair is missing.
        assertThat(refused.shortages()).extracting(Shortage::productId).containsExactly(chair);
    }

    private static String shortage(UUID product, int requested, int available) {
        return "{\"available\": %d, \"productId\": \"%s\", \"requested\": %d}"
                .formatted(available, product, requested);
    }

    private Map<UUID, Integer> quantities() {
        return stock.quantities(List.of(lamp, chair, UUID.randomUUID()));
    }

    private static Document document(int number) {
        return new Document(
                DocumentType.ORDER, new UUID(1, number), "SO-2026-%05d".formatted(number));
    }

    private static Document purchase(int number) {
        return new Document(
                DocumentType.PURCHASE_ORDER, new UUID(2, number), "PO-2026-%05d".formatted(number));
    }

    private static Movement movement(
            String type, int change, int quantityAfter, Document document) {
        return new Movement(
                type,
                change,
                quantityAfter,
                document.type().code(),
                document.id(),
                document.number(),
                SYSTEM);
    }

    private static void fill(UUID product, int quantity) {
        ADMIN.sql("insert into app.stock_items values (?, ?)").params(product, quantity).update();
    }

    private static List<Movement> movements(UUID product) {
        return ADMIN.sql(
                        """
                        select type, change, quantity_after, document_type, document_id,
                            document_number, created_by
                        from app.stock_movements where product_id = ? order by position
                        """)
                .param(product)
                .query(Movement.class)
                .list();
    }
}
