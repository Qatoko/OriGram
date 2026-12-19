package org.telegram.ui.minigames;

/** Advisory only: never prevents a player from using an unconventional team. */
final class CvsTeamAdvice {
    enum Advice { ADD_ATTACKER, ADD_ECONOMY, READY }
    static Advice evaluate(CvsBattleModel.Kind[] team) {
        int ranged = 0;
        boolean blogger = false;
        for (CvsBattleModel.Kind kind : team) {
            if (kind == CvsBattleModel.Kind.BLOGGER) blogger = true;
            if (kind.damage > 0 && kind != CvsBattleModel.Kind.ARGUMENT
                    && kind != CvsBattleModel.Kind.VOICE) ranged++;
        }
        if (ranged < 2) return Advice.ADD_ATTACKER;
        if (!blogger) return Advice.ADD_ECONOMY;
        return Advice.READY;
    }
}
