/*
 * Copyright contributors to the Galasa project
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package dev.galasa.simplatform.data;

import java.math.BigDecimal;

public class Account {
    private String     accountNumber;
    private String     sortCode;
    private BigDecimal balance;

    public Account(String accountNumber, String sortCode, double balance) {
        this.accountNumber = accountNumber;
        this.sortCode = sortCode;
        this.balance = BigDecimal.valueOf(balance);
    }

    public Account(String accountNumber, String sortCode, BigDecimal balance) {
        this.accountNumber = accountNumber;
        this.sortCode = sortCode;
        this.balance = balance;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getSortCode() {
        return sortCode;
    }

    public BigDecimal getBalance() {
        return balance;
    }
}
