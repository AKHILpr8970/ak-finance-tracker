package com.akfinance.tracker.upload;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds the ruled table in a picture of a Federal Bank statement by looking for its lines.
 * Knowing the exact cells means that a withdrawal can never be mistaken for a deposit.
 */
final class StatementTable {

    static final int DATE = 0;
    static final int VALUE_DATE = 1;
    static final int PARTICULARS = 2;
    static final int TRAN_ID = 4;
    static final int WITHDRAWAL = 6;
    static final int DEPOSIT = 7;
    static final int BALANCE = 8;
    static final int DR_CR = 9;
    private static final int COLUMNS = 10;

    /** Pixels darker than this (0 is black, 255 is white) count as ink. */
    private static final int INK = 160;
    /** A line may be fainter than text, but it must be this much darker than what is beside it. */
    private static final int LINE_CONTRAST = 40;

    private record Line(int position, int thickness) {
    }

    private StatementTable() {
    }

    /** Returns one array of cells per table row, or an empty list when there is no such table. */
    static List<Rectangle[]> findRows(BufferedImage image) {
        int width = image.getWidth();
        int maxThickness = Math.max(4, width / 150);
        // Far enough to step off a line, near enough not to reach the text beside it
        int distance = Math.max(3, width / 300);
        boolean[][] horizontalInk = lineInk(image, distance, true);
        boolean[][] verticalInk = lineInk(image, distance, false);

        List<int[]> bands = new ArrayList<>();
        List<Line> lines = horizontalLines(horizontalInk, width, maxThickness);
        for (int i = 0; i + 1 < lines.size(); i++) {
            int top = lines.get(i).position() + lines.get(i).thickness();
            int bottom = lines.get(i + 1).position();
            if (bottom - top >= width / 80) {
                bands.add(new int[] {top, bottom});
            }
        }

        // A column line runs through the rows of the table, but not through titles and footers
        List<int[]> tableRows = new ArrayList<>();
        int[] votes = new int[width];
        for (int[] band : bands) {
            List<Integer> found = verticalLines(verticalInk, band[0], band[1], width, maxThickness);
            if (found.size() >= COLUMNS - 1) {
                tableRows.add(band);
                found.forEach(x -> votes[x]++);
            }
        }
        List<Integer> columns = commonColumns(votes, tableRows.size(), maxThickness);
        if (columns.size() != COLUMNS + 1) {
            return List.of();
        }

        List<Rectangle[]> rows = new ArrayList<>();
        for (int[] band : tableRows) {
            Rectangle[] cells = new Rectangle[COLUMNS];
            for (int c = 0; c < COLUMNS; c++) {
                int left = columns.get(c) + maxThickness / 2;
                int right = columns.get(c + 1) - maxThickness / 2 + 1;
                cells[c] = new Rectangle(left, band[0] + 1, right - left, band[1] - band[0] - 2);
            }
            rows.add(cells);
        }
        return rows;
    }

    static boolean hasText(BufferedImage image, Rectangle cell) {
        int count = 0;
        for (int y = cell.y; y < cell.y + cell.height; y++) {
            for (int x = cell.x; x < cell.x + cell.width; x++) {
                if (brightness(image.getRGB(x, y)) < INK && ++count >= 4) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Marks pixels that are clearly darker than those a few pixels away on both sides. */
    private static boolean[][] lineInk(BufferedImage image, int distance, boolean horizontal) {
        int height = image.getHeight();
        int width = image.getWidth();
        int[][] brightness = new int[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                brightness[y][x] = brightness(image.getRGB(x, y));
            }
        }
        boolean[][] ink = new boolean[height][width];
        int dx = horizontal ? 0 : distance;
        int dy = horizontal ? distance : 0;
        for (int y = dy; y < height - dy; y++) {
            for (int x = dx; x < width - dx; x++) {
                int limit = brightness[y][x] + LINE_CONTRAST;
                ink[y][x] = limit < brightness[y - dy][x - dx] && limit < brightness[y + dy][x + dx];
            }
        }
        return ink;
    }

    private static int brightness(int rgb) {
        return (299 * (rgb >> 16 & 0xff) + 587 * (rgb >> 8 & 0xff) + 114 * (rgb & 0xff)) / 1000;
    }

    /** Thin dark lines across at least half of the picture. Thick ones are the space between pages. */
    private static List<Line> horizontalLines(boolean[][] ink, int width, int maxThickness) {
        List<Line> lines = new ArrayList<>();
        int start = -1;
        for (int y = 0; y <= ink.length; y++) {
            boolean dark = y < ink.length && longestRun(ink[y]) >= width / 2;
            if (dark && start < 0) {
                start = y;
            } else if (!dark && start >= 0) {
                if (y - start <= maxThickness) {
                    lines.add(new Line(start, y - start));
                }
                start = -1;
            }
        }
        return lines;
    }

    private static int longestRun(boolean[] row) {
        int longest = 0;
        int run = 0;
        int gap = 0;
        for (boolean dark : row) {
            if (dark) {
                run += gap + 1;
                gap = 0;
            } else if (++gap > 2) {
                run = 0;
                gap = 0;
            }
            longest = Math.max(longest, run);
        }
        return longest;
    }

    private static List<Integer> verticalLines(boolean[][] ink, int top, int bottom, int width, int maxThickness) {
        List<Integer> lines = new ArrayList<>();
        int start = -1;
        for (int x = 0; x <= width; x++) {
            boolean dark = false;
            if (x < width) {
                int count = 0;
                for (int y = top; y < bottom; y++) {
                    if (ink[y][x]) {
                        count++;
                    }
                }
                dark = count >= (bottom - top) * 0.9;
            }
            if (dark && start < 0) {
                start = x;
            } else if (!dark && start >= 0) {
                if (x - start <= maxThickness) {
                    lines.add((start + x - 1) / 2);
                }
                start = -1;
            }
        }
        return lines;
    }

    /** Positions where at least half of the rows have a line. */
    private static List<Integer> commonColumns(int[] votes, int rows, int maxThickness) {
        List<Integer> columns = new ArrayList<>();
        for (int x = 0; x < votes.length; x++) {
            if (votes[x] == 0) {
                continue;
            }
            int total = 0;
            int weighted = 0;
            int end = Math.min(votes.length, x + maxThickness);
            for (int i = x; i < end; i++) {
                total += votes[i];
                weighted += votes[i] * i;
            }
            if (total * 2 >= rows) {
                columns.add(Math.round((float) weighted / total));
                x = end - 1;
            }
        }
        return columns;
    }
}
