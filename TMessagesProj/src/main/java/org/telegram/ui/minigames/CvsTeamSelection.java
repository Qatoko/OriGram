package org.telegram.ui.minigames;

import java.util.ArrayList;

/** Team order is the order of selection, with a fixed maximum. */
final class CvsTeamSelection {
    private final ArrayList<Integer> order = new ArrayList<>();
    private final int candidates, limit;

    CvsTeamSelection(int candidates, int limit) {
        if (candidates < limit || limit < 1) throw new IllegalArgumentException("Invalid team size");
        this.candidates = candidates;
        this.limit = limit;
    }

    boolean toggle(int index) {
        if (index < 0 || index >= candidates) return false;
        int existing = order.indexOf(index);
        if (existing >= 0) {
            order.remove(existing);
            return true;
        }
        if (order.size() == limit) return false;
        order.add(index);
        return true;
    }

    boolean put(int index,int slot){
        if(index<0||index>=candidates||slot<0||slot>=limit)return false;
        int previous=order.indexOf(index);
        if(previous>=0)order.remove(previous);
        else if(full())return false;
        order.add(Math.min(slot,order.size()),index);
        return true;
    }

    int count() { return order.size(); }
    int position(int index) { return order.indexOf(index); }
    int at(int slot) { return order.get(slot); }
    boolean full() { return order.size() == limit; }
}
