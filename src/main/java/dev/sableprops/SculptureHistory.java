package dev.sableprops;

import java.util.ArrayDeque;
import java.util.Deque;

public final class SculptureHistory {
    private static final int LIMIT = 64;
    private final Deque<SculptureTransform> undo = new ArrayDeque<>();
    private final Deque<SculptureTransform> redo = new ArrayDeque<>();

    public void record(SculptureTransform before, SculptureTransform after) {
        if (before.sameValues(after)) {
            return;
        }
        undo.push(before);
        if (undo.size() > LIMIT) {
            undo.removeLast();
        }
        redo.clear();
    }

    public SculptureTransform undo(SculptureTransform current) {
        return restore(current, undo, redo);
    }

    public SculptureTransform redo(SculptureTransform current) {
        return restore(current, redo, undo);
    }

    private static SculptureTransform restore(SculptureTransform current, Deque<SculptureTransform> from,
        Deque<SculptureTransform> to) {
        if (from.isEmpty()) {
            return current;
        }
        to.push(current);
        return from.pop();
    }
}
