package com.mongzera.euclasedls.graphics.dialogs;

import org.junit.jupiter.api.Test;
import javax.swing.SwingUtilities;
import static org.junit.jupiter.api.Assertions.*;

class TimingControlTest {
    @Test
    void typingSteppingAndDraggingStayInSync() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var control = new TimingControl("Delay", 500, 10000);
            assertEquals("500", control.input.getText());
            control.input.setText("37");
            assertEquals(37, control.value());
            control.plus.doClick(0);
            assertEquals("38", control.input.getText());
            control.minus.doClick(0);
            assertEquals(37, control.value());
            control.slider.setValue(1);
            assertEquals("1", control.input.getText());
            assertFalse(control.minus.isEnabled());
            control.input.setText("10000");
            assertFalse(control.plus.isEnabled());
            for (String invalid : new String[]{"", "0", "10001", "1.5", "abc"}) {
                control.input.setText(invalid);
                assertFalse(control.validInput());
                assertFalse(control.minus.isEnabled());
            }
            control.slider.setValue(250);
            assertEquals("250", control.input.getText());
            assertTrue(control.validInput());
        });
    }
}
