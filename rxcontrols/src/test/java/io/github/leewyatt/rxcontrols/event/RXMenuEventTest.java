package io.github.leewyatt.rxcontrols.event;

import io.github.leewyatt.rxcontrols.RXPopupMenu;
import javafx.event.Event;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link RXMenuEvent}: the mandatory {@code RX_} EventType names, the
 * {@link Event#ANY} hierarchy, the carried close reason, and consumability (used
 * for the {@code onHiding} veto).
 */
public class RXMenuEventTest {

    @Test
    public void eventTypeNamesCarryRxPrefix() {
        assertEquals("RX_MENU", RXMenuEvent.ANY.getName());
        assertEquals("RX_MENU_SHOWING", RXMenuEvent.SHOWING.getName());
        assertEquals("RX_MENU_SHOWN", RXMenuEvent.SHOWN.getName());
        assertEquals("RX_MENU_HIDING", RXMenuEvent.HIDING.getName());
        assertEquals("RX_MENU_HIDDEN", RXMenuEvent.HIDDEN.getName());
    }

    @Test
    public void typesHangOffEventAny() {
        assertSame(Event.ANY, RXMenuEvent.ANY.getSuperType());
        assertSame(RXMenuEvent.ANY, RXMenuEvent.SHOWING.getSuperType());
        assertSame(RXMenuEvent.ANY, RXMenuEvent.HIDDEN.getSuperType());
    }

    @Test
    public void reasonCarriedForHiddenNullForShowing() {
        RXMenuEvent hidden = new RXMenuEvent(RXMenuEvent.HIDDEN, RXPopupMenu.CloseReason.ESCAPE);
        assertSame(RXPopupMenu.CloseReason.ESCAPE, hidden.getReason());

        RXMenuEvent showing = new RXMenuEvent(RXMenuEvent.SHOWING, null);
        assertNull(showing.getReason());
    }

    @Test
    public void consumeMarksVeto() {
        RXMenuEvent hiding = new RXMenuEvent(RXMenuEvent.HIDING, RXPopupMenu.CloseReason.PROGRAMMATIC);
        assertFalse(hiding.isConsumed());
        hiding.consume();
        assertTrue(hiding.isConsumed());
    }
}
