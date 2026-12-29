package com.akfinance.tracker.upload;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;

/**
 * Reads a PDF statement. The table lines are found in a picture of each page, and the exact
 * text is then taken from the PDF itself. A scanned PDF has no text, so its pages are read
 * like screenshots.
 */
@Component
public class PdfReader {

    private static final int MAX_PAGES = 100;
    private static final float DOTS_PER_INCH = 200;
    /** PDF positions are measured in 1/72 inch. */
    private static final float SCALE = DOTS_PER_INCH / 72;

    /** exact is false when any page had to be read as a picture. */
    record Result(List<RawRow> rows, boolean exact) {
    }

    private final ScreenshotReader pictures;

    public PdfReader(ScreenshotReader pictures) {
        this.pictures = pictures;
    }

    /** Throws InvalidPasswordException when the PDF is protected and the password is wrong. */
    Result read(byte[] file, String password) throws IOException {
        try (PDDocument document = Loader.loadPDF(file, password)) {
            if (document.getNumberOfPages() > MAX_PAGES) {
                throw new IOException("Too many pages");
            }
            PDFRenderer renderer = new PDFRenderer(document);
            List<RawRow> rows = new ArrayList<>();
            boolean exact = true;
            for (int page = 0; page < document.getNumberOfPages(); page++) {
                BufferedImage image = renderer.renderImageWithDPI(page, DOTS_PER_INCH, ImageType.RGB);
                List<TextPosition> letters = letters(document, page + 1);
                if (letters.isEmpty()) {
                    rows.addAll(pictures.read(image));
                    exact = false;
                } else {
                    StatementTable.findRows(image).forEach(cells -> rows.add(toRow(cells, letters)));
                }
            }
            return new Result(rows, exact);
        }
    }

    private static List<TextPosition> letters(PDDocument document, int pageNumber) throws IOException {
        List<TextPosition> letters = new ArrayList<>();
        PDFTextStripper stripper = new PDFTextStripper() {
            @Override
            protected void processTextPosition(TextPosition letter) {
                letters.add(letter);
            }
        };
        stripper.setStartPage(pageNumber);
        stripper.setEndPage(pageNumber);
        stripper.getText(document);
        return letters;
    }

    private static RawRow toRow(Rectangle[] cells, List<TextPosition> letters) {
        String[] texts = new String[cells.length];
        Arrays.setAll(texts, i -> textIn(cells[i], letters));
        return new RawRow(texts[StatementTable.DATE], texts[StatementTable.VALUE_DATE],
                texts[StatementTable.PARTICULARS], texts[StatementTable.TRAN_ID],
                texts[StatementTable.WITHDRAWAL], texts[StatementTable.DEPOSIT],
                texts[StatementTable.BALANCE], texts[StatementTable.DR_CR]);
    }

    private static String textIn(Rectangle cell, List<TextPosition> letters) {
        StringBuilder text = new StringBuilder();
        TextPosition previous = null;
        for (TextPosition letter : letters) {
            double x = (letter.getXDirAdj() + letter.getWidthDirAdj() / 2) * SCALE;
            double y = (letter.getYDirAdj() - letter.getHeightDir() / 2) * SCALE;
            if (!cell.contains(x, y)) {
                continue;
            }
            if (previous != null) {
                if (Math.abs(letter.getYDirAdj() - previous.getYDirAdj()) > letter.getHeightDir() / 2) {
                    text.append('\n');
                } else if (letter.getXDirAdj() - previous.getXDirAdj() - previous.getWidthDirAdj()
                        > letter.getWidthOfSpace() / 2) {
                    text.append(' ');
                }
            }
            text.append(letter.getUnicode());
            previous = letter;
        }
        return text.toString().replaceAll(" +", " ").strip();
    }
}
