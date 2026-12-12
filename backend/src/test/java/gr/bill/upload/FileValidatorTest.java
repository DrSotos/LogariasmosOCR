package gr.bill.upload;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class FileValidatorTest {
    // All fixtures are generated in memory and carry no personal details.
    private static byte[] image(String format) throws IOException {
        var bytes = new ByteArrayOutputStream();
        var bitmap = new BufferedImage(32, 32, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(bitmap, format, bytes));
        return bytes.toByteArray();
    }

    private static byte[] pdf(int pages) throws IOException {
        try (var document = new PDDocument()) {
            for (int i = 0; i < pages; i++) document.addPage(new PDPage());
            var bytes = new ByteArrayOutputStream();
            document.save(bytes);
            return bytes.toByteArray();
        }
    }

    @Test
    void acceptsSupportedImagesAndMultipageScans() throws IOException {
        assertEquals("image/png", FileValidator.detect(image("png")));
        assertEquals("image/jpeg", FileValidator.detect(image("jpg")));
        assertEquals("application/pdf", FileValidator.detect(pdf(2)));
    }

    @Test
    void rejectsUnsupportedOrOversizedDocuments() {
        assertThrows(IOException.class, () -> FileValidator.detect(image("gif")));
        assertThrows(IOException.class, () -> FileValidator.detect(pdf(31)));
        assertThrows(IOException.class, () -> FileValidator.detect(pdf(0)));
        assertThrows(IOException.class, () -> FileValidator.detect(new byte[0]));
    }

    @Test
    void rejectsHeaderOnlyDocuments() {
        assertThrows(IOException.class, () -> FileValidator.detect("%PDF-1.7".getBytes()));
        assertThrows(IOException.class, () -> FileValidator.detect(new byte[] {
                (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10
        }));
    }
}
