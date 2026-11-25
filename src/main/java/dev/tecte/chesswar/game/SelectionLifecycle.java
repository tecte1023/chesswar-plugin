package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.piece.PieceFormation;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.Arrays;
import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class SelectionLifecycle {
    private final UUID[] whiteSlots = new UUID[PieceFormation.BACK_RANK_SIZE];
    private final UUID[] blackSlots = new UUID[PieceFormation.BACK_RANK_SIZE];

    public static SelectionLifecycle create(final SimulationEventBus eventBus) {
        var lifecycle = new SelectionLifecycle();
        eventBus.subscribe(GameStopEvent.class, lifecycle::onGameStop);
        return lifecycle;
    }

    public SelectionResult select(final UUID playerId, final Team playerTeam, final SelectionSlot slot) {
        if (playerTeam != slot.team()) {
            return SelectionResult.WRONG_TEAM;
        }

        UUID[] teamSlots = playerTeam == Team.WHITE ? whiteSlots : blackSlots;
        int file = slot.file();
        UUID currentOwner = teamSlots[file];
        if (playerId.equals(currentOwner)) {
            return SelectionResult.ALREADY_SELECTED;
        }

        if (currentOwner != null) {
            return SelectionResult.ALREADY_TAKEN;
        }

        int previousFile = findSelectedFile(teamSlots, playerId);
        if (previousFile >= 0) {
            teamSlots[previousFile] = null;
        }

        teamSlots[file] = playerId;
        return SelectionResult.SUCCESS;
    }

    private void onGameStop(final GameStopEvent event) {
        Arrays.fill(whiteSlots, null);
        Arrays.fill(blackSlots, null);
    }

    private int findSelectedFile(final UUID[] teamSlots, final UUID playerId) {
        for (int file = 0; file < teamSlots.length; file++) {
            if (playerId.equals(teamSlots[file])) {
                return file;
            }
        }

        return -1;
    }
}
