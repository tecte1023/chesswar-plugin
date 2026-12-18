package dev.tecte.chesswar.game;

import dev.tecte.chesswar.core.SimulationEventBus;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class OrderingLifecycle {
    private static final UUID[] EMPTY_SLOTS = new UUID[0];

    private final TeamRegistry teamRegistry;
    private final SimulationEventBus eventBus;
    private final Set<UUID> readyPlayers = new HashSet<>();
    private UUID[] whiteSlots = EMPTY_SLOTS;
    private UUID[] blackSlots = EMPTY_SLOTS;

    public static OrderingLifecycle create(final TeamRegistry teamRegistry, final SimulationEventBus eventBus) {
        var lifecycle = new OrderingLifecycle(teamRegistry, eventBus);
        eventBus.subscribe(GameStopEvent.class, lifecycle::onGameStop);
        return lifecycle;
    }

    void start() {
        whiteSlots = new UUID[teamRegistry.sizeOf(Team.WHITE)];
        blackSlots = new UUID[teamRegistry.sizeOf(Team.BLACK)];
        readyPlayers.clear();
    }

    void reset() {
        whiteSlots = EMPTY_SLOTS;
        blackSlots = EMPTY_SLOTS;
        readyPlayers.clear();
    }

    public OrderSlotResult toggleSlot(final UUID playerId, final int orderIndex) {
        Team team = teamRegistry.teamOf(playerId);
        UUID[] teamSlots = slotsOf(team);
        UUID currentOwner = teamSlots[orderIndex];
        if (playerId.equals(currentOwner)) {
            teamSlots[orderIndex] = null;
            readyPlayers.remove(playerId);
            eventBus.publish(new OrderUpdateEvent(team));

            return OrderSlotResult.RELEASED;
        }

        if (currentOwner != null) {
            return OrderSlotResult.ALREADY_TAKEN;
        }

        int previousIndex = findOrderIndex(teamSlots, playerId);
        if (previousIndex >= 0) {
            teamSlots[previousIndex] = null;
            readyPlayers.remove(playerId);
        }

        teamSlots[orderIndex] = playerId;
        eventBus.publish(new OrderUpdateEvent(team));

        return OrderSlotResult.CLAIMED;
    }

    public OrderReadyResult toggleReady(final UUID playerId) {
        Team team = teamRegistry.teamOf(playerId);

        if (readyPlayers.remove(playerId)) {
            eventBus.publish(new OrderUpdateEvent(team));
            return OrderReadyResult.UNREADY;
        }

        if (findOrderIndex(slotsOf(team), playerId) < 0) {
            return OrderReadyResult.UNASSIGNED;
        }

        readyPlayers.add(playerId);
        eventBus.publish(new OrderUpdateEvent(team));

        return OrderReadyResult.READY;
    }

    void finalizeOrdering() {
        finalizeTeam(whiteSlots, teamRegistry.membersOf(Team.WHITE));
        finalizeTeam(blackSlots, teamRegistry.membersOf(Team.BLACK));
    }

    public int slotCount(final Team team) {
        return slotsOf(team).length;
    }

    public UUID playerAt(final Team team, final int orderIndex) {
        return slotsOf(team)[orderIndex];
    }

    public boolean isReady(final UUID playerId) {
        return readyPlayers.contains(playerId);
    }

    public int readyCount(final Team team) {
        int count = 0;
        for (UUID playerId : slotsOf(team)) {
            if (playerId != null && readyPlayers.contains(playerId)) {
                count++;
            }
        }

        return count;
    }

    boolean isAllReady() {
        return readyPlayers.size() == whiteSlots.length + blackSlots.length;
    }

    private void onGameStop(final GameStopEvent event) {
        reset();
    }

    private void finalizeTeam(final UUID[] teamSlots, final Set<UUID> members) {
        if (teamSlots.length == 0) {
            return;
        }

        List<UUID> unassignedMembers = new ArrayList<>();
        for (UUID memberId : members) {
            if (findOrderIndex(teamSlots, memberId) < 0) {
                unassignedMembers.add(memberId);
            }
        }

        if (unassignedMembers.isEmpty()) {
            return;
        }

        List<Integer> emptyIndices = new ArrayList<>();
        for (int i = 0; i < teamSlots.length; i++) {
            if (teamSlots[i] == null) {
                emptyIndices.add(i);
            }
        }

        Collections.shuffle(emptyIndices, ThreadLocalRandom.current());
        for (int i = 0; i < unassignedMembers.size(); i++) {
            teamSlots[emptyIndices.get(i)] = unassignedMembers.get(i);
        }
    }

    private UUID[] slotsOf(final Team team) {
        return team == Team.WHITE ? whiteSlots : blackSlots;
    }

    private int findOrderIndex(final UUID[] teamSlots, final UUID playerId) {
        for (int i = 0; i < teamSlots.length; i++) {
            if (playerId.equals(teamSlots[i])) {
                return i;
            }
        }

        return -1;
    }
}
