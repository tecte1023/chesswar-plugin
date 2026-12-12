package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.SimulationEvent;

import java.util.UUID;

public record PieceSelectEvent(UUID playerId, SelectionSlot slot) implements SimulationEvent {
}
