package dev.dsmp.economy.payguard;

import dev.dsmp.economy.core.BalanceReader;
import java.math.*;
import java.util.regex.Pattern;

/** Payer fee for balance estimates. An explicit server-reported fee always takes precedence. */
public final class PaymentTax {
    private static final BigDecimal RATE=new BigDecimal("0.02");
    private static final Pattern EXPLICIT=Pattern.compile("(?i)\\(\\s*\\+\\s*\\$[^()]*\\btax\\s*\\)");
    private PaymentTax(){}
    public static BigDecimal fee(BigDecimal amount){if(amount.signum()<0)throw new IllegalArgumentException("Negative payment amount");return amount.multiply(RATE).setScale(2,RoundingMode.HALF_UP);}
    public static Long walletDelta(String message,Long confirmedDelta){
        if(confirmedDelta==null||confirmedDelta>=0||message!=null&&EXPLICIT.matcher(BalanceReader.readable(message)).find())return confirmedDelta;
        try{long cents=Math.negateExact(confirmedDelta);long tax=fee(BigDecimal.valueOf(cents,2)).movePointRight(2).longValueExact();return Math.negateExact(Math.addExact(cents,tax));}catch(ArithmeticException ex){return null;}
    }
}
