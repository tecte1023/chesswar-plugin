package dev.tecte.chesswar.board;

import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.World;

import java.util.UUID;

@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class Barracks {
    private static final int DEFAULT_OFFSET_BLOCKS = 5 + (BoardState.BOARD_SIZE * BoardState.TILE_SIZE);
    private static final int WHITE_SPAWN_RANK = 6;
    private static final int BLACK_SPAWN_RANK = 1;

    private final Team team;
    private final BoardState board;

    static Barracks deriveFrom(final Team team, final BoardState mainBoard) {
        int offset = team == Team.WHITE ? -DEFAULT_OFFSET_BLOCKS : DEFAULT_OFFSET_BLOCKS;
        return new Barracks(team, mainBoard.shiftForward(offset));
    }

    public Location toSpawnLoc(final World world) {
        int spawnRank = team == Team.WHITE ? WHITE_SPAWN_RANK : BLACK_SPAWN_RANK;
        Location loc = board.toRowCenterWorldPos(spawnRank).toLocation(world);
        loc.setYaw(team == Team.WHITE ? board.oppositeYaw() : board.yaw());
        return loc;
    }

    public Location toDisplayLoc(final int file, final World world) {
        Location loc = board.toWorldPos(new GridPoint(file, team.backRank())).toLocation(world);
        loc.setYaw(team == Team.WHITE ? board.yaw() : board.oppositeYaw());
        return loc;
    }

    public boolean contains(final Location loc) {
        if (!loc.getWorld().getUID().equals(board.worldId())) {
            return false;
        }

        return board.isInBounds(board.toGridPos(loc.toVector()));
    }

    public UUID worldId() {
        return board.worldId();
    }
}
