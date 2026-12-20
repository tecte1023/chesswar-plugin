package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.piece.PieceFormation;
import dev.tecte.chesswar.piece.PieceType;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class SelectionLifecycle {
    private final TeamRegistry teamRegistry;
    private final SimulationEventBus eventBus;
    private final UUID[] whiteSlots = new UUID[PieceFormation.BACK_RANK_SIZE];
    private final UUID[] blackSlots = new UUID[PieceFormation.BACK_RANK_SIZE];

    public static SelectionLifecycle create(final TeamRegistry teamRegistry, final SimulationEventBus eventBus) {
        var lifecycle = new SelectionLifecycle(teamRegistry, eventBus);
        eventBus.subscribe(GameStopEvent.class, lifecycle::onGameStop);
        return lifecycle;
    }

    void reset() {
        Arrays.fill(whiteSlots, null);
        Arrays.fill(blackSlots, null);
    }

    public SelectionResult select(final UUID playerId, final SelectionSlot slot) {
        Team playerTeam = teamRegistry.teamOf(playerId);
        if (playerTeam != slot.team()) {
            return SelectionResult.WRONG_TEAM;
        }

        UUID[] teamSlots = slotsOf(playerTeam);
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
        eventBus.publish(new PieceSelectEvent(playerId, slot));

        return SelectionResult.SUCCESS;
    }

    void finalizeSelection() {
        finalizeTeam(whiteSlots, teamRegistry.membersOf(Team.WHITE));
        finalizeTeam(blackSlots, teamRegistry.membersOf(Team.BLACK));
    }

    public UUID assignedPlayer(final Team team, final int file) {
        return slotsOf(team)[file];
    }

    public PieceType assignedPiece(final Team team, final UUID playerId) {
        return PieceFormation.backRankAt(findSelectedFile(slotsOf(team), playerId));
    }

    boolean isAllSelected() {
        return countSelected(whiteSlots) == teamRegistry.sizeOf(Team.WHITE)
                && countSelected(blackSlots) == teamRegistry.sizeOf(Team.BLACK);
    }

    private void onGameStop(final GameStopEvent event) {
        reset();
    }

    private void finalizeTeam(final UUID[] teamSlots, final Set<UUID> members) {
        if (members.isEmpty()) {
            return;
        }

        List<UUID> unselectedMembers = collectUnselectedMembers(teamSlots, members);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        if (teamSlots[PieceFormation.KING_FILE] == null) {
            assignKing(teamSlots, members, unselectedMembers, random);
        }

        if (!unselectedMembers.isEmpty()) {
            assignRemainingMembers(teamSlots, unselectedMembers, random);
        }
    }

    private List<UUID> collectUnselectedMembers(final UUID[] teamSlots, final Set<UUID> members) {
        List<UUID> unselectedMembers = new ArrayList<>();
        for (UUID memberId : members) {
            if (findSelectedFile(teamSlots, memberId) < 0) {
                unselectedMembers.add(memberId);
            }
        }

        return unselectedMembers;
    }

    private void assignKing(
            final UUID[] teamSlots,
            final Set<UUID> members,
            final List<UUID> unselectedMembers,
            final ThreadLocalRandom random
    ) {
        if (!unselectedMembers.isEmpty()) {
            UUID chosenKing = unselectedMembers.remove(random.nextInt(unselectedMembers.size()));
            teamSlots[PieceFormation.KING_FILE] = chosenKing;
            return;
        }

        List<UUID> memberList = new ArrayList<>(members);
        UUID chosenKing = memberList.get(random.nextInt(memberList.size()));
        int previousFile = findSelectedFile(teamSlots, chosenKing);

        teamSlots[previousFile] = null;
        teamSlots[PieceFormation.KING_FILE] = chosenKing;
    }

    private void assignRemainingMembers(
            final UUID[] teamSlots,
            final List<UUID> unselectedMembers,
            final ThreadLocalRandom random
    ) {
        List<Integer> emptyFiles = new ArrayList<>();
        for (int file = 0; file < teamSlots.length; file++) {
            if (teamSlots[file] == null) {
                emptyFiles.add(file);
            }
        }

        Collections.shuffle(emptyFiles, random);
        for (int i = 0; i < unselectedMembers.size(); i++) {
            teamSlots[emptyFiles.get(i)] = unselectedMembers.get(i);
        }
    }

    private int countSelected(final UUID[] teamSlots) {
        int count = 0;
        for (UUID playerId : teamSlots) {
            if (playerId != null) {
                count++;
            }
        }

        return count;
    }

    private UUID[] slotsOf(final Team team) {
        return team == Team.WHITE ? whiteSlots : blackSlots;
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
