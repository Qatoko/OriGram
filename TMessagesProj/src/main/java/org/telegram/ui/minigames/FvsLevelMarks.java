package org.telegram.ui.minigames;

/** One bit per unique level objective; ordinary victory is also an objective.
 * Persistent identifiers are supplied by the future campaign content, not a transient list position. */
final class FvsLevelMarks {
    static final int VICTORY=1,CHALLENGE_ONE=2,CHALLENGE_TWO=4,ALL=7;
    private FvsLevelMarks(){}
    static int merge(int before,int earned){return (before|earned)&ALL;}
    static int count(int mask){return Integer.bitCount(mask&ALL);}
    static int added(int before,int earned){return count(merge(before,earned))-count(before);}
    static boolean validId(String id){return id!=null&&id.length()<=80&&id.matches("[a-z0-9][a-z0-9_.-]*");}
}
