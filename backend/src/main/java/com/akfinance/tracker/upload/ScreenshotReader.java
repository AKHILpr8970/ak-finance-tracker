package com.akfinance.tracker.upload;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.sourceforge.tess4j.ITessAPI.TessPageIteratorLevel;
import net.sourceforge.tess4j.Tesseract;
import net.sourceforge.tess4j.Word;
import net.sourceforge.tess4j.util.LoadLibs;
import org.springframework.stereotype.Component;

/** Reads the text of a statement screenshot with Tesseract. Nothing leaves this computer. */
@Component
public class ScreenshotReader {

    /** Tables are enlarged to about this width, because Tesseract reads tiny letters badly. */
    private static final int TARGET_TABLE_WIDTH = 2800;
    static final String UNREADABLE = "?";
    private static final int PADDING = 24;
    private static final int CELLS_PER_PICTURE = 50;

    private String dataPath;

    /**
     * The transaction number is left empty, because one wrong digit would make it useless.
     * Returns no rows when the picture does not contain the expected table.
     */
    List<RawRow> read(BufferedImage image) {
        List<Rectangle[]> rows = StatementTable.findRows(image);
        if (rows.isEmpty()) {
            return List.of();
        }
        String[] date = readColumn(image, rows, StatementTable.DATE, "0123456789-ABCDEFGJLMNOPRSTUVY");
        String[] valueDate = readColumn(image, rows, StatementTable.VALUE_DATE, "0123456789-ABCDEFGJLMNOPRSTUVY");
        String[] particulars = readColumn(image, rows, StatementTable.PARTICULARS, "");
        String[] withdrawal = readColumn(image, rows, StatementTable.WITHDRAWAL, "0123456789.");
        String[] deposit = readColumn(image, rows, StatementTable.DEPOSIT, "0123456789.");
        String[] balance = readColumn(image, rows, StatementTable.BALANCE, "0123456789.");
        String[] drCr = readColumn(image, rows, StatementTable.DR_CR, "CDRr");

        List<RawRow> result = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            result.add(new RawRow(date[i], valueDate[i], particulars[i], "",
                    withdrawal[i], deposit[i], balance[i], drCr[i]));
        }
        return result;
    }

    /** Copies the cells of one column below each other, without the table lines, and reads them together. */
    private String[] readColumn(BufferedImage image, List<Rectangle[]> rows, int column, String allowed) {
        String[] texts = new String[rows.size()];
        Arrays.fill(texts, "");
        List<Integer> filled = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            if (StatementTable.hasText(image, rows.get(i)[column])) {
                filled.add(i);
            }
        }
        for (int from = 0; from < filled.size(); from += CELLS_PER_PICTURE) {
            List<Integer> part = filled.subList(from, Math.min(filled.size(), from + CELLS_PER_PICTURE));
            readCells(image, rows, column, allowed, part, texts);
        }
        // Never lose a cell that has something in it
        filled.stream().filter(i -> texts[i].isEmpty()).forEach(i -> texts[i] = UNREADABLE);
        return texts;
    }

    private void readCells(BufferedImage image, List<Rectangle[]> rows, int column, String allowed,
            List<Integer> part, String[] texts) {
        Rectangle[] first = rows.getFirst();
        int tableWidth = first[first.length - 1].x + first[first.length - 1].width - first[0].x;
        double scale = Math.max(1, (double) TARGET_TABLE_WIDTH / tableWidth);

        int[] bottoms = new int[part.size()];
        int height = PADDING;
        for (int i = 0; i < part.size(); i++) {
            height += (int) Math.ceil(rows.get(part.get(i))[column].height * scale);
            bottoms[i] = height;
        }
        int width = (int) Math.ceil(first[column].width * scale) + 2 * PADDING;
        BufferedImage strip = new BufferedImage(width, height + PADDING, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = strip.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, strip.getWidth(), strip.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        for (int i = 0; i < part.size(); i++) {
            Rectangle cell = rows.get(part.get(i))[column];
            int top = i == 0 ? PADDING : bottoms[i - 1];
            g.drawImage(image.getSubimage(cell.x, cell.y, cell.width, cell.height),
                    PADDING, top, (int) Math.ceil(cell.width * scale), bottoms[i] - top, null);
        }
        g.dispose();

        for (Word line : tesseract(allowed).getWords(strip, TessPageIteratorLevel.RIL_TEXTLINE)) {
            int middle = (int) line.getBoundingBox().getCenterY();
            int i = 0;
            while (i < bottoms.length - 1 && middle >= bottoms[i]) {
                i++;
            }
            int row = part.get(i);
            texts[row] = (texts[row] + "\n" + line.getText().strip()).strip();
        }
    }

    private Tesseract tesseract(String allowed) {
        Tesseract tesseract = new Tesseract();
        tesseract.setDatapath(dataPath());
        tesseract.setLanguage("eng");
        tesseract.setPageSegMode(6); // One even block of text
        tesseract.setVariable("user_defined_dpi", "300");
        tesseract.setVariable("tessedit_char_whitelist", allowed);
        return tesseract;
    }

    /** The English data comes inside the Tess4J library and is unpacked once. */
    private synchronized String dataPath() {
        if (dataPath == null) {
            dataPath = LoadLibs.extractTessResources("tessdata").getAbsolutePath();
        }
        return dataPath;
    }
}
