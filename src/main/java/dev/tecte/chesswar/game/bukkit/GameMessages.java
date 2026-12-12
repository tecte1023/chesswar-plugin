package dev.tecte.chesswar.game.bukkit;

import dev.tecte.chesswar.piece.PieceType;
import dev.tecte.chesswar.piece.Team;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.bukkit.Bukkit;

import java.util.UUID;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class GameMessages {
    static String pieceName(final PieceType type) {
        return switch (type) {
            case PAWN -> "폰";
            case KNIGHT -> "나이트";
            case BISHOP -> "비숍";
            case ROOK -> "룩";
            case QUEEN -> "퀸";
            case KING -> "킹";
        };
    }

    static String teamName(final Team team) {
        return team == Team.WHITE ? "백" : "흑";
    }

    static String playerName(final UUID playerId) {
        String name = Bukkit.getOfflinePlayer(playerId).getName();
        return name != null ? name : "알 수 없음";
    }
}
