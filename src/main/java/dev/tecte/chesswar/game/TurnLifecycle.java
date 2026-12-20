package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.Entity;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.piece.CombatComponent;
import dev.tecte.chesswar.piece.PieceDeathEvent;
import dev.tecte.chesswar.piece.PlayerComponent;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class TurnLifecycle {
    public static final int INITIAL_TEAM_TICKS = 20 * 60 * 10;
    public static final int OVERTIME_TICKS = 20 * 30;
    private static final Entity[] EMPTY_QUEUE = new Entity[0];

    private final SimulationEventBus eventBus;
    private final Set<UUID> participants = new HashSet<>();
    private Entity[] whiteQueue = EMPTY_QUEUE;
    private Entity[] blackQueue = EMPTY_QUEUE;
    private Team currentTeam;
    @Getter
    private Entity currentPiece;
    private int whiteCursor;
    private int blackCursor;
    private int whiteRemainingTicks;
    private int blackRemainingTicks;
    private int overtimeTicks;

    public static TurnLifecycle create(final SimulationEventBus eventBus) {
        var lifecycle = new TurnLifecycle(eventBus);

        eventBus.subscribe(PieceDeathEvent.class, lifecycle::onPieceDeath);
        eventBus.subscribe(GameStopEvent.class, lifecycle::onGameStop);

        return lifecycle;
    }

    void tick() {
        if (consumeTeamTick(currentTeam)) {
            return;
        }

        overtimeTicks--;
        if (overtimeTicks <= 0) {
            eventBus.publish(new TurnTimeoutEvent(currentPiece));
            advanceTurn();
        }
    }

    void start(final List<Entity> whitePieces, final List<Entity> blackPieces) {
        whiteQueue = whitePieces.toArray(EMPTY_QUEUE);
        blackQueue = blackPieces.toArray(EMPTY_QUEUE);
        whiteCursor = 0;
        blackCursor = 0;
        participants.clear();
        registerParticipants(whiteQueue);
        registerParticipants(blackQueue);

        whiteRemainingTicks = INITIAL_TEAM_TICKS;
        blackRemainingTicks = INITIAL_TEAM_TICKS;
        overtimeTicks = OVERTIME_TICKS;
        currentTeam = whiteQueue.length == 0 ? Team.BLACK : Team.WHITE;
        currentPiece = selectNextAlivePiece(currentTeam);
    }

    void reset() {
        whiteQueue = EMPTY_QUEUE;
        blackQueue = EMPTY_QUEUE;
        whiteCursor = 0;
        blackCursor = 0;
        participants.clear();
        whiteRemainingTicks = 0;
        blackRemainingTicks = 0;
        overtimeTicks = 0;
        currentTeam = null;
        currentPiece = null;
    }

    public void advanceTurn() {
        if (currentPiece == null) {
            return;
        }

        Team nextTeam = currentTeam.opposite();
        Entity nextPiece = selectNextAlivePiece(nextTeam);
        if (nextPiece == null) {
            nextTeam = currentTeam;
            nextPiece = selectNextAlivePiece(nextTeam);
        }

        currentTeam = nextTeam;
        currentPiece = nextPiece;
        overtimeTicks = OVERTIME_TICKS;
        eventBus.publish(new TurnStartEvent(nextPiece));
    }

    public boolean isParticipant(final UUID playerId) {
        return participants.contains(playerId);
    }

    public boolean isTurnOwner(final UUID playerId) {
        return currentPiece != null
                && currentPiece.component(PlayerComponent.class).playerId().equals(playerId);
    }

    public int remainingTeamTicks(final Team team) {
        return team == Team.WHITE ? whiteRemainingTicks : blackRemainingTicks;
    }

    private void onPieceDeath(final PieceDeathEvent event) {
        Entity piece = event.piece();
        if (piece.hasComponent(PlayerComponent.class)) {
            participants.remove(piece.component(PlayerComponent.class).playerId());
        }
    }

    private void onGameStop(final GameStopEvent event) {
        reset();
    }

    private boolean consumeTeamTick(final Team team) {
        if (team == Team.WHITE) {
            if (whiteRemainingTicks > 0) {
                whiteRemainingTicks--;
                return true;
            }

            return false;
        }

        if (blackRemainingTicks > 0) {
            blackRemainingTicks--;
            return true;
        }

        return false;
    }

    private void registerParticipants(final Entity[] queue) {
        for (Entity piece : queue) {
            participants.add(piece.component(PlayerComponent.class).playerId());
        }
    }

    private Entity selectNextAlivePiece(final Team team) {
        Entity[] queue = queueOf(team);
        int size = queue.length;
        if (size == 0) {
            return null;
        }

        int startIndex = cursorOf(team);
        for (int i = 0; i < size; i++) {
            int index = (startIndex + i) % size;
            Entity candidate = queue[index];
            if (!candidate.component(CombatComponent.class).isDead()) {
                updateCursor(team, (index + 1) % size);
                return candidate;
            }
        }

        return null;
    }

    private Entity[] queueOf(final Team team) {
        return team == Team.WHITE ? whiteQueue : blackQueue;
    }

    private int cursorOf(final Team team) {
        return team == Team.WHITE ? whiteCursor : blackCursor;
    }

    private void updateCursor(final Team team, final int nextCursor) {
        if (team == Team.WHITE) {
            whiteCursor = nextCursor;
        } else {
            blackCursor = nextCursor;
        }
    }
}
