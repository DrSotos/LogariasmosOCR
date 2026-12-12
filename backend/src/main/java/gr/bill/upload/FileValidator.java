package gr.bill.upload;

import org.apache.pdfbox.Loader;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;

/** Identify the document from its contents. Keep the original bytes intact for vision. */
public final class FileValidator {
    private FileValidator() {}

    public static String detect(byte[] data) throws IOException {
        try {
            if (data.length >= 5 && data[0] == '%' && data[1] == 'P'
                    && data[2] == 'D' && data[3] == 'F' && data[4] == '-') {
                try (var pdf = Loader.loadPDF(data)) {
                    if (pdf.isEncrypted() || pdf.getNumberOfPages() < 1 || pdf.getNumberOfPages() > 30) {
                        throw new IOException();
                    }
                    return "application/pdf";
                }
            }
            return detectImage(data);
        } catch (RuntimeException malformed) {
            // Some image codecs signal corrupt input through unchecked exceptions.
            throw new IOException();
        }
    }

    private static String detectImage(byte[] data) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException();
            }
            ImageReader reader = readers.next();
            try {
                String mime = switch (reader.getFormatName().toUpperCase(Locale.ROOT)) {
                    case "JPEG" -> "image/jpeg";
                    case "PNG" -> "image/png";
                    default -> throw new IOException();
                };
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > 50_000_000L) {
                    throw new IOException();
                }
                // Validate pixel decoding without allocating the full photo as a second bitmap.
                var params = reader.getDefaultReadParam();
                params.setSourceSubsampling(4, 4, 0, 0);
                reader.read(0, params);
                return mime;
            } finally {
                reader.dispose();
            }
        }
    }
}
