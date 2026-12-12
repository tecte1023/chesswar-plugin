package dev.tecte.chesswar.piece;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.util.List;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class PieceFormation {
    private static final List<PieceType> BACK_RANK = List.of(
            PieceType.ROOK,
            PieceType.KNIGHT,
            PieceType.BISHOP,
            PieceType.QUEEN,
            PieceType.KING,
            PieceType.BISHOP,
            PieceType.KNIGHT,
            PieceType.ROOK
    );

    public static final int BACK_RANK_SIZE = BACK_RANK.size();
    public static final int KING_FILE = BACK_RANK.indexOf(PieceType.KING);

    public static PieceType backRankAt(final int file) {
        return BACK_RANK.get(file);
    }
}
