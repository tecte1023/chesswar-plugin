package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.SimulationEvent;
import dev.tecte.chesswar.piece.Team;

public record OrderUpdateEvent(Team team) implements SimulationEvent {
}
