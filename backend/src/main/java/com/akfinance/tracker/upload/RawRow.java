package com.akfinance.tracker.upload;

/** The text of one table row exactly as it was read, mistakes included. */
record RawRow(String date, String valueDate, String particulars, String tranId,
        String withdrawal, String deposit, String balance, String drCr) {
}
