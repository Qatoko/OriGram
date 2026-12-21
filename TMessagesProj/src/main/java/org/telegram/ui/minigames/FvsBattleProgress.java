package org.telegram.ui.minigames;

/** Battle-local facts for future objectives and conditional perks.
 * No callbacks into the simulation, persistent rewards or UI dependencies.
 * Only committed actions and actual resource transfers are recorded. */
final class FvsBattleProgress {
    enum Event {
        PURCHASE, ALLY_LOST, ENEMY_LOST, ALLY_REMOVED, PRODUCED, PASSIVE_INCOME,
        STAR_COLLECTED, BANK_DEPOSIT, BANK_STARTED, WIFI_DRAINED, BREACH, WAVE, WIN, LOSS
    }
    private final long[] counts=new long[Event.values().length], amounts=new long[Event.values().length];
    private final java.util.EnumSet<FvsUnit> used=java.util.EnumSet.noneOf(FvsUnit.class);
    private final java.util.EnumSet<FvsUnit> sequence=java.util.EnumSet.noneOf(FvsUnit.class);
    private float elapsed,lastPurchase;
    private boolean finished;
    private FvsUnit lastUnit;
    void advance(float dt){if(!finished&&Float.isFinite(dt)&&dt>0&&dt<=.1f)elapsed+=dt;}
    void record(Event event,int amount){
        if(finished||event==null||amount<0)return;
        counts[event.ordinal()]++;amounts[event.ordinal()]+=amount;
        if(event==Event.WIN||event==Event.LOSS)finished=true;
    }
    void purchase(FvsUnit unit,int amount){
        if(finished||unit==null||amount<=0)return;
        record(Event.PURCHASE,amount);
        used.add(unit);
        if(sequence.contains(unit))sequence.clear();
        sequence.add(unit);lastUnit=unit;lastPurchase=elapsed;
    }
    long count(Event e){return counts[e.ordinal()];}
    long amount(Event e){return amounts[e.ordinal()];}
    int uniqueUnits(){return used.size();}
    int differentInSequence(){return sequence.size();}
    FvsUnit lastPurchased(){return lastUnit;}
    float elapsed(){return elapsed;}
    float secondsWithoutPurchase(){return Math.max(0,elapsed-lastPurchase);}
    boolean finished(){return finished;}
}
