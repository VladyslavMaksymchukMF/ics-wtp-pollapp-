package com.example.pollapp.dto;

/** One choice option together with how many respondents selected it. */
public class OptionCount {
    private final String label;
    private final long count;
    private final int percent;

    public OptionCount(String label, long count, int percent) {
        this.label = label;
        this.count = count;
        this.percent = percent;
    }

    public String getLabel() { return label; }
    public long getCount() { return count; }
    public int getPercent() { return percent; }
}
