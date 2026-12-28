package com.mongzera.euclasedls.graphics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EditorHistoryTest {
    @Test
    void boundsHistoryAndPreservesRedoAcrossNoOps() {
        var history = new EditorHistory();
        var doc = new CircuitDocument();
        var note = doc.add(CircuitGate.Kind.NOTE, 0, 0);
        history.reset(doc);
        for (int i = 1; i <= 101; i++) {
            note.x = i;
            assertTrue(history.record(doc));
        }
        for (int i = 100; i > 0; i--) {
            doc = history.undo();
            assertEquals(i, doc.gates().getFirst().x);
        }
        assertNull(history.undo());
        assertFalse(history.record(doc));
        doc = history.redo();
        assertEquals(2, doc.gates().getFirst().x);
        doc.gates().getFirst().x = -1;
        assertTrue(history.record(doc));
        assertNull(history.redo());
        history.reset(doc);
        assertNull(history.undo());
    }
}
