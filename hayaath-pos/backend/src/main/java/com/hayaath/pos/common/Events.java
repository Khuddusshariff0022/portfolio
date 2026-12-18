package com.hayaath.pos.common;

import java.util.Map;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Pushes small "something changed" messages to every connected screen
 * (counter, captains, kitchen) over WebSocket topic /topic/events.
 * Screens reload what they show when they get one.
 *
 * Inside a database transaction the message is sent only after the change is saved,
 * so a screen that reloads straight away always sees it.
 */
@Component
public class Events {
    public static final String TABLES = "TABLES", KOT = "KOT", BILL = "BILL", MENU = "MENU", SETTINGS = "SETTINGS";
    private final SimpMessagingTemplate ws;

    public Events(SimpMessagingTemplate ws) { this.ws = ws; }

    public void send(String type, Long tableId) {
        Map<String, Object> msg = Map.of("type", type, "tableId", tableId == null ? 0 : tableId);
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { ws.convertAndSend("/topic/events", msg); }
            });
        } else {
            ws.convertAndSend("/topic/events", msg);
        }
    }

    public void send(String type) { send(type, null); }
}
