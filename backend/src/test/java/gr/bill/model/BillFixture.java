package gr.bill.model;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.List;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

final class BillFixture {
    private static final String BILL = """
            Λογαριασμός ηλεκτρικής ενέργειας
            Ονοματεπώνυμο κατόχου: Άννα Δοκιμή
            Διεύθυνση παροχής: Οδός Δείγματος 12, 012 34 Αθήνα
            Αριθμός παροχής: 0 12345678-9
            """;
    private static final String TERMS = "Γενικές πληροφορίες για την προστασία του περιβάλλοντος και την ανακύκλωση";

    static byte[] multipagePdf() throws Exception {
        var fontFile = List.of("C:/Windows/Fonts/arial.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
                "/System/Library/Fonts/Supplemental/Arial.ttf").stream().map(File::new).filter(File::isFile).findFirst();
        assumeTrue(fontFile.isPresent());
        try (var pdf = new PDDocument()) {
            var font = PDType0Font.load(pdf, fontFile.get());
            for (String text : List.of(TERMS, BILL)) {
                var page = new PDPage();
                pdf.addPage(page);
                try (var out = new PDPageContentStream(pdf, page)) {
                    out.beginText();
                    out.setFont(font, 10);
                    out.newLineAtOffset(25, 700);
                    for (String line : text.lines().toList()) {
                        out.showText(line);
                        out.newLineAtOffset(0, -16);
                    }
                    out.endText();
                }
            }
            var buffer = new ByteArrayOutputStream();
            pdf.save(buffer);
            return buffer.toByteArray();
        }
    }
}
