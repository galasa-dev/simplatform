/*
 * Copyright contributors to the Galasa project
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package dev.galasa.simplatform.application;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.Test;

import dev.galasa.simplatform.exceptions.InsufficientBalanceException;

public class BankTest {

    private final Bank bank = new Bank();

    @Test
    public void testConcurrentTransfersMoveEveryCent() throws Exception {
        bank.openAccount("CONC00001", "11-11-11", 100);
        bank.openAccount("CONC00002", "11-11-11", 0);

        int refused = transferConcurrently("CONC00001", "CONC00002", 0.01, 200);

        assertEquals(0, refused);
        assertEquals(98.00, bank.getBalance("CONC00001"), 0.001);
        assertEquals(2.00, bank.getBalance("CONC00002"), 0.001);
    }

    @Test
    public void testConcurrentTransfersCannotOverdraw() throws Exception {
        bank.openAccount("CONC00003", "11-11-11", 0.50);
        bank.openAccount("CONC00004", "11-11-11", 0);

        int refused = transferConcurrently("CONC00003", "CONC00004", 0.01, 100);

        assertEquals(50, refused);
        assertEquals(0.00, bank.getBalance("CONC00003"), 0.001);
        assertEquals(0.50, bank.getBalance("CONC00004"), 0.001);
    }

    private int transferConcurrently(String source, String target, double amount, int transfers) throws Exception {
        ExecutorService tellers = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> outcomes = new ArrayList<>();
        for (int i = 0; i < transfers; i++) {
            outcomes.add(tellers.submit(() -> {
                start.await();
                try {
                    bank.transferMoney(source, target, amount);
                    return true;
                } catch (InsufficientBalanceException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        int refused = 0;
        for (Future<Boolean> outcome : outcomes) {
            if (!outcome.get()) {
                refused++;
            }
        }
        tellers.shutdown();
        return refused;
    }
}
