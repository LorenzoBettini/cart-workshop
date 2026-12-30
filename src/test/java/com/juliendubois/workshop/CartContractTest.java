package com.juliendubois.workshop;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class CartContractTest extends HttpFixture {
    @Test
    void repeatedAddsAccumulateAndPersistTheServerPrice() throws Exception {
        var firstResponse = add(1, 1);
        assertThat(firstResponse.statusCode()).isEqualTo(200);
        var firstCart = json.readTree(firstResponse.body());
        assertThat(firstCart.get("itemCount").asInt()).isEqualTo(1);
        assertThat(firstCart.get("totalCents").asInt()).isEqualTo(1000);

        var secondResponse = add(1, 1);
        assertThat(secondResponse.statusCode()).isEqualTo(200);
        var secondCart = json.readTree(secondResponse.body());
        assertThat(secondCart.get("itemCount").asInt()).isEqualTo(2);
        assertThat(secondCart.get("totalCents").asInt()).isEqualTo(2000);
        assertCartItem(secondCart.get("items").get(0), 1, "Notebook", 1000, 2, 2000);

        var persistedCart = cart();
        assertThat(persistedCart).isEqualTo(secondCart);
        assertThat(storedQuantity(1)).isEqualTo(2);
    }

    @Test
    void addingMultipleUnitsAccumulatesAndPreservesOtherProducts() throws Exception {
        assertThat(add(2, 1).statusCode()).isEqualTo(200);
        assertThat(add(1, 3).statusCode()).isEqualTo(200);

        var response = add(1, 2);

        assertThat(response.statusCode()).isEqualTo(200);
        var updatedCart = json.readTree(response.body());
        assertThat(updatedCart.get("itemCount").asInt()).isEqualTo(6);
        assertThat(updatedCart.get("totalCents").asInt()).isEqualTo(6200);
        assertThat(updatedCart.get("items").size()).isEqualTo(2);
        assertCartItem(updatedCart.get("items").get(0), 1, "Notebook", 1000, 5, 5000);
        assertCartItem(updatedCart.get("items").get(1), 2, "Coffee mug", 1200, 1, 1200);
        assertThat(storedQuantity(1)).isEqualTo(5);
        assertThat(storedQuantity(2)).isEqualTo(1);
    }

    @Test
    void addingANewProductUsesItsServerPrice() throws Exception {
        var response = add(2, 2);

        assertThat(response.statusCode()).isEqualTo(200);
        var addedCart = json.readTree(response.body());
        assertThat(addedCart.get("itemCount").asInt()).isEqualTo(2);
        assertThat(addedCart.get("totalCents").asInt()).isEqualTo(2400);
        assertThat(addedCart.get("items").size()).isEqualTo(1);
        assertCartItem(addedCart.get("items").get(0), 2, "Coffee mug", 1200, 2, 2400);
        assertThat(storedQuantity(2)).isEqualTo(2);
    }

    @Test
    void enforcesIndividualAndAccumulatedQuantityLimitsWithoutChangingState() throws Exception {
        var initialResponse = add(1, 98);
        assertThat(initialResponse.statusCode()).isEqualTo(200);
        var initialCart = json.readTree(initialResponse.body());
        assertThat(initialCart.get("totalCents").asInt()).isEqualTo(98000);

        assertThat(add(1, 2).statusCode()).isEqualTo(400);
        assertThat(cart()).isEqualTo(initialCart);
        assertThat(storedQuantity(1)).isEqualTo(98);

        var boundaryResponse = add(1, 1);
        assertThat(boundaryResponse.statusCode()).isEqualTo(200);
        var boundaryCart = json.readTree(boundaryResponse.body());
        assertThat(boundaryCart.get("itemCount").asInt()).isEqualTo(99);
        assertThat(boundaryCart.get("totalCents").asInt()).isEqualTo(99000);
        assertCartItem(boundaryCart.get("items").get(0), 1, "Notebook", 1000, 99, 99000);

        assertThat(add(1, 1).statusCode()).isEqualTo(400);
        assertThat(add(1, 0).statusCode()).isEqualTo(400);
        assertThat(add(1, 100).statusCode()).isEqualTo(400);
        assertThat(cart()).isEqualTo(boundaryCart);
        assertThat(storedQuantity(1)).isEqualTo(99);
    }

    private void assertCartItem(JsonNode item, long productId, String name, int priceCents, int quantity,
            int lineTotalCents) {
        assertThat(item.get("productId").asLong()).isEqualTo(productId);
        assertThat(item.get("name").asText()).isEqualTo(name);
        assertThat(item.get("priceCents").asInt()).isEqualTo(priceCents);
        assertThat(item.get("quantity").asInt()).isEqualTo(quantity);
        assertThat(item.get("lineTotalCents").asInt()).isEqualTo(lineTotalCents);
    }
}
