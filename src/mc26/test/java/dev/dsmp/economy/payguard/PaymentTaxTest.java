package dev.dsmp.economy.payguard;

import dev.dsmp.economy.core.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class PaymentTaxTest {
    @Test void billionReviewShowsTwentyMillionFeeAndOnePointZeroTwoBillionTotal(){var r=PayRequest.parse("pay Alex 1b").orElseThrow();assertTrue(r.requiresConfirmation());assertEquals("$20,000,000",r.fullTax());assertEquals("$1,020,000,000",r.fullTotal());assertEquals("pay Alex 1b",r.command());assertEquals(0,new BigDecimal("1020000000").compareTo(r.total()));}
    @Test void feeRoundsToCurrencyCentsAndHasNoInventedMinimum(){assertEquals(new BigDecimal("0.01"),PaymentTax.fee(new BigDecimal("0.25")));assertEquals(new BigDecimal("0.00"),PaymentTax.fee(new BigDecimal("0.01")));assertEquals(new BigDecimal("0.02"),PaymentTax.fee(BigDecimal.ONE));assertThrows(IllegalArgumentException.class,()->PaymentTax.fee(new BigDecimal("-1")));}
    @Test void outgoingReceiptsWithoutFeeUseTwoPercentIncludingSmallPayments(){assertEquals(-10_200L,PaymentTax.walletDelta("You paid Alex $100",-10_000L));assertEquals(-102L,PaymentTax.walletDelta("You payed Alex $1",-100L));assertEquals(-102_000_000_000L,PaymentTax.walletDelta("You paid Alex $1B",-100_000_000_000L));}
    @Test void explicitServerFeeWinsAndIsNeverChargedTwice(){assertEquals(-200L,PaymentTax.walletDelta("You paid Alex $1 (+$1 tax)",-200L));assertEquals(-10_200L,PaymentTax.walletDelta("You paid Alex $100 (+$2 tax)",-10_200L));assertEquals(-100L,PaymentTax.walletDelta("You paid Alex $1 (+$0 tax)",-100L));assertEquals(-200L,PaymentTax.walletDelta("§aYou paid Alex $1 (+ $ 1 tax )",-200L));}
    @Test void incomingMissingAndUnsupportedLargeDeltasStaySafe(){assertEquals(10_000L,PaymentTax.walletDelta("Alex paid you $100",10_000L));assertNull(PaymentTax.walletDelta("Unrelated message",null));assertNull(PaymentTax.walletDelta("You paid Alex a huge amount",-Long.MAX_VALUE));assertNull(PaymentTax.walletDelta("invalid",Long.MIN_VALUE));assertEquals(-102L,PaymentTax.walletDelta("You paid tax $1",-100L));}
    @Test void ordinaryPaymentBalanceChangesIncludeFeeWithoutRecordingResults(){var ledger=new Ledger();var wallet=new WalletTracker();wallet.manualBalance(100_000L,ledger,100);var d=new PaymentDetector();var result=d.receiveDetailed("You paid Alex $100",ledger,200,60_000,"Me",false);var delta=PaymentTax.walletDelta("You paid Alex $100",result.walletDelta());assertTrue(wallet.payment(delta,ledger,200));assertEquals(89_800L,ledger.balance().orElseThrow());assertTrue(wallet.estimated());assertTrue(ledger.recentBets().isEmpty());assertTrue(ledger.playerNets().isEmpty());}
}
