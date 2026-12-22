package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.Entity;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.piece.CombatComponent;
import dev.tecte.chesswar.piece.PlayerComponent;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.UUID;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class TurnLifecycle {
    public static final int BASE_TURN_TICKS = 20 * 30;
    public static final int TURN_INCREMENT_TICKS = 20 * 10;
    public static final int MAX_TURN_TICKS = 20 * 60;
    private static final Entity[] EMPTY_QUEUE = new Entity[0];

    private final SimulationEventBus eventBus;
    private Entity[] whiteQueue = EMPTY_QUEUE;
    private Entity[] blackQueue = EMPTY_QUEUE;
    private Team currentTeam;
    @Getter
    private Entity currentPiece;
    private int whiteCursor;
    private int blackCursor;
    private int whiteRemainingTicks;
    private int blackRemainingTicks;

    public static TurnLifecycle create(final SimulationEventBus eventBus) {
        var lifecycle = new TurnLifecycle(eventBus);
        eventBus.subscribe(GameStopEvent.class, lifecycle::onGameStop);
        return lifecycle;
    }

    void tick() {
        int remainingTicks = currentTeam == Team.WHITE ? --whiteRemainingTicks : --blackRemainingTicks;
        if (remainingTicks > 0) {
            return;
        }

        eventBus.publish(new TurnTimeoutEvent(currentPiece));
        switchTurn(0);
    }

    void start(final List<Entity> whitePieces, final List<Entity> blackPieces) {
        whiteQueue = whitePieces.toArray(EMPTY_QUEUE);
        blackQueue = blackPieces.toArray(EMPTY_QUEUE);
        whiteCursor = 0;
        blackCursor = 0;

        whiteRemainingTicks = BASE_TURN_TICKS;
        blackRemainingTicks = BASE_TURN_TICKS;
        selectNextTurn(Team.WHITE);
    }

    void reset() {
        whiteQueue = EMPTY_QUEUE;
        blackQueue = EMPTY_QUEUE;
        whiteCursor = 0;
        blackCursor = 0;
        whiteRemainingTicks = 0;
        blackRemainingTicks = 0;
        currentTeam = null;
        currentPiece = null;
    }

    public void advanceTurn() {
        switchTurn(TURN_INCREMENT_TICKS);
    }

    public boolean isTurnOwner(final UUID playerId) {
        return currentPiece.component(PlayerComponent.class).playerId().equals(playerId);
    }

    public int remainingTeamTicks(final Team team) {
        return team == Team.WHITE ? whiteRemainingTicks : blackRemainingTicks;
    }

    private void onGameStop(final GameStopEvent event) {
        reset();
    }

    private void switchTurn(final int bonusTicks) {
        replenishTeamTicks(currentTeam, bonusTicks);
        selectNextTurn(currentTeam.opposite());
        eventBus.publish(new TurnStartEvent(currentPiece));
    }

    private void replenishTeamTicks(final Team team, final int bonusTicks) {
        int updatedTicks = Math.clamp(
                remainingTeamTicks(team) + bonusTicks,
                BASE_TURN_TICKS,
                MAX_TURN_TICKS
        );

        if (team == Team.WHITE) {
            whiteRemainingTicks = updatedTicks;
        } else {
            blackRemainingTicks = updatedTicks;
        }
    }

    private void selectNextTurn(final Team preferredTeam) {
        if (trySelectTurn(preferredTeam)) {
            return;
        }

        if (trySelectTurn(preferredTeam.opposite())) {
            return;
        }

        whiteCursor = 0;
        blackCursor = 0;

        if (!trySelectTurn(Team.WHITE)) {
            trySelectTurn(Team.BLACK);
        }
    }

    private boolean trySelectTurn(final Team team) {
        Entity[] queue = team == Team.WHITE ? whiteQueue : blackQueue;
        int startIndex = team == Team.WHITE ? whiteCursor : blackCursor;
        int nextIndex = findNextAliveIndex(queue, startIndex);
        if (nextIndex < 0) {
            return false;
        }

        currentTeam = team;
        currentPiece = queue[nextIndex];
        updateCursor(team, nextIndex + 1);

        return true;
    }

    private int findNextAliveIndex(final Entity[] queue, final int startIndex) {
        for (int i = startIndex; i < queue.length; i++) {
            if (!queue[i].component(CombatComponent.class).isDead()) {
                return i;
            }
        }

        return -1;
    }

    private void updateCursor(final Team team, final int nextCursor) {
        if (team == Team.WHITE) {
            whiteCursor = nextCursor;
        } else {
            blackCursor = nextCursor;
        }
    }
}
