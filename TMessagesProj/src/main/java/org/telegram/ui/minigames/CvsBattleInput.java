package org.telegram.ui.minigames;

/** Explicit one-shot placement. An idle field tap never spends resources. */
final class CvsBattleInput {
    private int fighter=-1;
    private boolean removing;
    int fighter() { return fighter; }
    boolean removing() { return removing; }
    boolean hasAction() { return removing || fighter>=0; }
    void cancel() { fighter=-1; removing=false; }
    boolean select(CvsBattleModel b,int index) {
        if(!b.canPlace(index)) { cancel(); return false; }
        boolean same=fighter==index && !removing;
        removing=false;
        fighter=same?-1:index;
        return true;
    }
    void setRemoving(boolean value) {
        fighter=-1;
        removing=value;
    }
    void validate(CvsBattleModel b) {
        if(fighter>=0 && !b.canPlace(fighter)) fighter=-1;
    }
    boolean apply(CvsBattleModel b,int row,int col) {
        if(!hasAction()) return false;
        boolean accepted=removing?b.remove(row,col):b.place(row,col,fighter);
        if(accepted) cancel();
        else validate(b);
        return accepted;
    }
}
