package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.Entity;
import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.core.Tickable;
import dev.tecte.chesswar.piece.PieceComponent;
import dev.tecte.chesswar.piece.PieceDeathEvent;
import dev.tecte.chesswar.piece.PieceType;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class GameLifecycle implements Tickable {
    public static final int SELECTION_TICKS = 20 * 60 * 5;
    public static final int SHORTENED_SELECTION_TICKS = 20 * 10;
    public static final int ORDERING_TICKS = 20 * 60 * 3;
    public static final int SHORTENED_ORDERING_TICKS = 20 * 10;
    public static final int ENDING_TICKS = 20 * 5;

    private final TeamRegistry teamRegistry;
    private final SelectionLifecycle selectionLifecycle;
    private final OrderingLifecycle orderingLifecycle;
    private final TurnLifecycle turnLifecycle;
    private final SimulationEventBus eventBus;
    private GamePhase phase = GamePhase.WAITING;
    private int phaseTicks;

    public static GameLifecycle create(
            final TeamRegistry teamRegistry,
            final SelectionLifecycle selectionLifecycle,
            final OrderingLifecycle orderingLifecycle,
            final TurnLifecycle turnLifecycle,
            final SimulationEventBus eventBus
    ) {
        var lifecycle = new GameLifecycle(
                teamRegistry,
                selectionLifecycle,
                orderingLifecycle,
                turnLifecycle,
                eventBus
        );

        eventBus.subscribe(PieceSelectEvent.class, lifecycle::onPieceSelect);
        eventBus.subscribe(OrderUpdateEvent.class, lifecycle::onOrderUpdate);
        eventBus.subscribe(PieceDeathEvent.class, lifecycle::onPieceDeath);

        return lifecycle;
    }

    @Override
    public void tick() {
        switch (phase) {
            case WAITING -> {}
            case SELECTING -> tickSelecting();
            case ORDERING -> tickOrdering();
            case BATTLE -> turnLifecycle.tick();
            case ENDING -> tickEnding();
        }
    }

    public GameStartResult startSelection() {
        if (phase != GamePhase.WAITING) {
            return GameStartResult.ALREADY_STARTED;
        }

        if (teamRegistry.sizeOf(Team.WHITE) == 0 && teamRegistry.sizeOf(Team.BLACK) == 0) {
            return GameStartResult.NO_PLAYERS;
        }

        selectionLifecycle.reset();
        phaseTicks = SELECTION_TICKS;
        phase = GamePhase.SELECTING;
        eventBus.publish(new SelectionStartEvent());

        return GameStartResult.SUCCESS;
    }

    public GameStartResult start(final List<Entity> playerPieces) {
        if (phase != GamePhase.WAITING) {
            return GameStartResult.ALREADY_STARTED;
        }

        if (playerPieces.isEmpty()) {
            return GameStartResult.NO_PLAYERS;
        }

        List<Entity> whitePieces = new ArrayList<>();
        List<Entity> blackPieces = new ArrayList<>();

        for (Entity piece : playerPieces) {
            if (piece.component(PieceComponent.class).team() == Team.WHITE) {
                whitePieces.add(piece);
            } else {
                blackPieces.add(piece);
            }
        }

        Comparator<Entity> byId = Comparator.comparingInt(Entity::id);
        whitePieces.sort(byId);
        blackPieces.sort(byId);

        turnLifecycle.start(whitePieces, blackPieces);
        phaseTicks = 0;
        phase = GamePhase.BATTLE;
        eventBus.publish(new GameStartEvent(playerPieces));
        eventBus.publish(new TurnStartEvent(turnLifecycle.currentPiece()));

        return GameStartResult.SUCCESS;
    }

    public void stop() {
        if (phase == GamePhase.WAITING) {
            return;
        }

        phaseTicks = 0;
        phase = GamePhase.WAITING;
        eventBus.publish(new GameStopEvent());
    }

    public boolean isWaiting() {
        return phase == GamePhase.WAITING;
    }

    public boolean isSelecting() {
        return phase == GamePhase.SELECTING;
    }

    public boolean isOrdering() {
        return phase == GamePhase.ORDERING;
    }

    public boolean isBattle() {
        return phase == GamePhase.BATTLE;
    }

    public boolean isRunning() {
        return phase != GamePhase.WAITING;
    }

    private void onPieceSelect(final PieceSelectEvent event) {
        if (phase != GamePhase.SELECTING || phaseTicks <= SHORTENED_SELECTION_TICKS) {
            return;
        }

        if (!selectionLifecycle.isAllSelected()) {
            return;
        }

        phaseTicks = SHORTENED_SELECTION_TICKS;
        eventBus.publish(new SelectionTimerShortenEvent());
    }

    private void onOrderUpdate(final OrderUpdateEvent event) {
        if (phase != GamePhase.ORDERING || phaseTicks <= SHORTENED_ORDERING_TICKS) {
            return;
        }

        if (!orderingLifecycle.isAllReady()) {
            return;
        }

        phaseTicks = SHORTENED_ORDERING_TICKS;
        eventBus.publish(new OrderingTimerShortenEvent());
    }

    private void onPieceDeath(final PieceDeathEvent event) {
        if (phase != GamePhase.BATTLE) {
            return;
        }

        var pieceComponent = event.piece().component(PieceComponent.class);
        if (pieceComponent.type() != PieceType.KING) {
            return;
        }

        turnLifecycle.reset();
        phaseTicks = ENDING_TICKS;
        phase = GamePhase.ENDING;
        eventBus.publish(new GameWinEvent(pieceComponent.team().opposite()));
    }

    private void tickSelecting() {
        phaseTicks--;
        if (phaseTicks <= 0) {
            completeSelection();
        }
    }

    private void completeSelection() {
        selectionLifecycle.finalizeSelection();
        orderingLifecycle.start();
        phaseTicks = ORDERING_TICKS;
        phase = GamePhase.ORDERING;
        eventBus.publish(new SelectionCompleteEvent());
        eventBus.publish(new OrderingStartEvent());
    }

    private void tickOrdering() {
        phaseTicks--;
        if (phaseTicks <= 0) {
            completeOrdering();
        }
    }

    private void completeOrdering() {
        orderingLifecycle.finalizeOrdering();
        phase = GamePhase.WAITING;
        eventBus.publish(new OrderingCompleteEvent());
    }

    private void tickEnding() {
        phaseTicks--;
        if (phaseTicks <= 0) {
            stop();
        }
    }
}
