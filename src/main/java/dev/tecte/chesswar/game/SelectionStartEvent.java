package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.SimulationEvent;

import java.util.Set;
import java.util.UUID;

public record SelectionStartEvent(Set<UUID> whiteMembers, Set<UUID> blackMembers) implements SimulationEvent {
}
