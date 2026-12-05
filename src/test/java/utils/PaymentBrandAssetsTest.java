package utils;

import javafx.scene.image.Image;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentBrandAssetsTest {
    @Test
    void paymentBrandLogosAreBundledAsReadableImages() throws IOException {
        assertReadableImage("/images/payment/wave-logo.png");
        assertReadableImage("/images/payment/orange-money.png");
        assertReadableImage("/images/payment/free-money.png");
    }

    private static void assertReadableImage(String resourcePath) throws IOException {
        try (InputStream input = PaymentBrandAssetsTest.class.getResourceAsStream(resourcePath)) {
            assertNotNull(input, "Resource absent : " + resourcePath);
            Image image = new Image(input);
            assertFalse(image.isError(), "Image illisible : " + resourcePath);
            assertTrue(image.getWidth() > 0);
            assertTrue(image.getHeight() > 0);
        }
    }
}
