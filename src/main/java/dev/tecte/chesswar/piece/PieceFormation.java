package dev.tecte.chesswar.piece;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PieceFormation {
    private static final PieceType[] BACK_RANK = {
            PieceType.ROOK,
            PieceType.KNIGHT,
            PieceType.BISHOP,
            PieceType.QUEEN,
            PieceType.KING,
            PieceType.BISHOP,
            PieceType.KNIGHT,
            PieceType.ROOK
    };

    public static final int BACK_RANK_SIZE = BACK_RANK.length;

    public static PieceType backRankAt(final int file) {
        return BACK_RANK[file];
    }
}
