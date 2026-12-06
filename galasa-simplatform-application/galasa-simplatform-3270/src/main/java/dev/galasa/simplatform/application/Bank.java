/*
 * Copyright contributors to the Galasa project
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package dev.galasa.simplatform.application;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

import dev.galasa.simplatform.data.Account;
import dev.galasa.simplatform.db.Database;
import dev.galasa.simplatform.exceptions.AccountNotFoundException;
import dev.galasa.simplatform.exceptions.DuplicateAccountException;
import dev.galasa.simplatform.exceptions.InsufficientBalanceException;

public class Bank {
    private Logger          log      = Logger.getLogger("Simplatform");
    private static Database database = null;

    // The database works out the new balance and the overdraft check in one statement, so a
    // concurrent update cannot be lost or slip past the check. The check compares doubles, as
    // the Java check it replaces did, so an amount too large for a DECIMAL is refused.
    private static final String ADD_TO_BALANCE    = "UPDATE ACCOUNTS SET BALANCE = BALANCE + CAST(? AS DECIMAL(31,16)) WHERE ACCOUNT_NUM = ?";
    private static final String TAKE_FROM_BALANCE = ADD_TO_BALANCE + " AND BALANCE >= CAST(? AS DOUBLE)";

    public Bank() {
        if (database == null)
            database = new Database();
    }

    private Account getAccount(String accountNumber) throws AccountNotFoundException {
        log.info("Searching for account: " + accountNumber);
        if (!accountExists(accountNumber)) {
            log.info("Account: " + accountNumber + " not found");
            throw new AccountNotFoundException("Account: " + accountNumber + " not found");
        }

        ResultSet results = database
                .getExecutionResults("SELECT * FROM ACCOUNTS WHERE ACCOUNT_NUM = ?", accountNumber);

        try {
            results.next();
            log.info("Account: " + accountNumber + " found");
            return new Account(results.getString(1), results.getString(2), results.getBigDecimal(3));
        } catch (SQLException se) {
            return null;
        }
    }

    public void transferMoney(String sourceAccount, String targetAccount, double amount)
            throws AccountNotFoundException, InsufficientBalanceException {
        log.info("Transfering  " + amount + " from account: " + sourceAccount + " to account: " + targetAccount);
        getAccount(sourceAccount);
        getAccount(targetAccount);

        changeBalances(amount < 0 ? targetAccount : sourceAccount,
                balanceChange(sourceAccount, amount * -1), balanceChange(targetAccount, amount));
    }

    public boolean accountExists(String account) {
        log.info("Checking if account: " + account + " exists");
        ResultSet results = database
                .getExecutionResults("SELECT * FROM ACCOUNTS WHERE ACCOUNT_NUM = ?", account);
        try {
            if (results.next()) {
                log.info("Account exists");
                return true;
            } else {
                log.info("Account doesn't exist");
                return false;
            }
        } catch (SQLException e) {
            log.info("Account doesn't exist");
            return false;
        }
    }

    public String getSortCode(String account) throws AccountNotFoundException {
        return getAccount(account).getSortCode();
    }

    public double getBalance(String account) throws AccountNotFoundException {
        return getAccount(account).getBalance().doubleValue();
    }

    public void openAccount(String account, String sortCode) throws DuplicateAccountException {
        this.openAccount(account, sortCode, 0);
    }

    public boolean openAccount(String account, String sortCode, double amount) throws DuplicateAccountException {
        if (accountExists(account)) {
            log.info("Account: " + account + " already exists at this bank");
            throw new DuplicateAccountException("Account: " + account + " already exists at this bank");
        }
        log.info("Creating account: " + account);
        return database.execute("INSERT INTO ACCOUNTS ( ACCOUNT_NUM, SORT_CODE, BALANCE) VALUES (?,?,?)", account,sortCode,Double.toString(amount));
    }

    public void creditAccount(String account, double amount)
            throws InsufficientBalanceException, AccountNotFoundException {
        log.info("Crediting account: " + account + " with: " + amount);
        getAccount(account);
        changeBalances(account, balanceChange(account, amount));
    }

    private String[] balanceChange(String account, double amount) throws InsufficientBalanceException {
        if (amount == Double.NEGATIVE_INFINITY) {
            // No balance covers it, and BigDecimal cannot hold it
            throw new InsufficientBalanceException("Account: " + account + "has insufficient funds");
        }
        String value = BigDecimal.valueOf(amount).toPlainString();
        if (amount < 0) {
            return new String[] { TAKE_FROM_BALANCE, value, account, BigDecimal.valueOf(amount * -1).toPlainString() };
        }
        return new String[] { ADD_TO_BALANCE, value, account };
    }

    private void changeBalances(String debitedAccount, String[]... changes) throws InsufficientBalanceException {
        try {
            if (!database.executeAtomically(changes)) {
                throw new InsufficientBalanceException("Account: " + debitedAccount + "has insufficient funds");
            }
        } catch (SQLException se) {
            log.log(Level.SEVERE, "Balances not changed", se);
        }
    }

	public String getDatabaseException() {
		return database.getExceptionMessage();
	}

}
