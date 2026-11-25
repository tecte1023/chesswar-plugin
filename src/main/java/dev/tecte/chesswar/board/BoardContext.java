package dev.tecte.chesswar.board;

import dev.tecte.chesswar.piece.Team;
import org.bukkit.Location;
import org.bukkit.util.Vector;

import java.util.UUID;

public final class BoardContext {
    private BoardState state;
    private Barracks whiteBarracks;
    private Barracks blackBarracks;

    public void setup(final Location loc) {
        state = BoardState.create(loc);
        whiteBarracks = Barracks.deriveFrom(Team.WHITE, state);
        blackBarracks = Barracks.deriveFrom(Team.BLACK, state);
    }

    public Vector toWorldPos(final GridPoint gridPos) {
        return state.toWorldPos(gridPos);
    }

    public GridPoint toGridPos(final Vector worldPos) {
        return state.toGridPos(worldPos);
    }

    public Barracks barracksOf(final Team team) {
        return team == Team.WHITE ? whiteBarracks : blackBarracks;
    }

    public boolean isSetup() {
        return state != null;
    }

    public boolean isInBounds(final GridPoint gridPos) {
        return state.isInBounds(gridPos);
    }

    public UUID worldId() {
        return state.worldId();
    }

    public float yaw() {
        return state.yaw();
    }

    public float oppositeYaw() {
        return state.oppositeYaw();
    }
}
