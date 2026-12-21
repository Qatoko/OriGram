package org.telegram.ui.minigames;
import org.junit.Test;
import static org.junit.Assert.*;
public class FvsExchangeTest {
    @Test public void feeAndRounding(){
        assertEquals(80,FvsExchange.receive(100));
        assertEquals(0,FvsExchange.receive(1));
        assertEquals(1,FvsExchange.receive(2));
        assertEquals(64,FvsExchange.receive(FvsExchange.receive(100)));
        assertFalse(FvsExchange.valid(1,0,1));
    }
    @Test public void balancesAndCap(){
        assertFalse(FvsExchange.valid(99,0,100));
        assertFalse(FvsExchange.valid(100,FvsExchange.CAP,2));
        assertEquals(2,FvsExchange.maximum(100,FvsExchange.CAP-1));
        assertTrue(FvsExchange.valid(100,FvsExchange.CAP-1,2));
        assertFalse(FvsExchange.valid(100,FvsExchange.CAP-1,3));
        assertEquals(799999,FvsExchange.receive(FvsExchange.CAP));
    }
}
