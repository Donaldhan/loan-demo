package com.loandemo.reconciliation;

import java.util.List;

public record MatchResult(int total, int matched, int unmatched, List<DiffCandidate> diffs) {
}
