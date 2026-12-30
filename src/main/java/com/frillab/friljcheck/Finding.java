package com.frillab.friljcheck;

import java.util.Comparator;

record Finding(
        String rule, String category, Rule.Severity severity,
        String file, long line, long column, String message, String recommendation) {

    static final Comparator<Finding> ORDER = Comparator.comparing(Finding::file)
            .thenComparingLong(Finding::line)
            .thenComparingLong(Finding::column)
            .thenComparing(Finding::rule)
            .thenComparing(Finding::message);
}
