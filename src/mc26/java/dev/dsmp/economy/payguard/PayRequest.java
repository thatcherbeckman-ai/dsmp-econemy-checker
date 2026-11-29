package dev.dsmp.economy.payguard;

import java.math.*;
import java.text.*;
import java.util.*;
import java.util.regex.Pattern;

/** Bounded exact-decimal parsing; no floating-point threshold rounding or server requests. */
public record PayRequest(String command,String recipient,BigDecimal amount) {
    public static final BigDecimal LIMIT=new BigDecimal("1000000000");
    private static final Pattern NUMBER=Pattern.compile("[+]?(?:[0-9]+(?:\\.[0-9]+)?|\\.[0-9]+)(?:[eE][+-]?[0-9]{1,3})?");
    public PayRequest { if(command==null||recipient==null||amount==null||amount.signum()<=0)throw new IllegalArgumentException("Invalid payment request."); }
    public boolean requiresConfirmation(){return amount.compareTo(LIMIT)>=0;}
    public static Optional<PayRequest> parse(String raw){
        if(raw==null)return Optional.empty();String command=raw.strip();if(command.startsWith("/"))command=command.substring(1);String[] parts=command.split("\\s+");
        String verb=parts.length==0?"":parts[0].toLowerCase(Locale.ROOT);if(!verb.equals("pay")&&!verb.matches("[a-z0-9_.-]+:pay"))return Optional.empty();if(parts.length<3)return Optional.empty();
        if(command.length()>512||command.chars().anyMatch(Character::isISOControl)||parts[1].length()>64||parts[2].length()>128)throw new IllegalArgumentException("Payment blocked: command or recipient is invalid.");
        String token=parts[2];if(token.startsWith("$"))token=token.substring(1);int power=0;
        if(!token.isEmpty())switch(Character.toLowerCase(token.charAt(token.length()-1))){case 'k'->power=3;case 'm'->power=6;case 'b'->power=9;case 't'->power=12;default->{}}
        if(power!=0)token=token.substring(0,token.length()-1);
        if(token.contains(",")){if(!token.matches("[+]?[0-9]{1,3}(?:,[0-9]{3})+(?:\\.[0-9]+)?"))throw invalid();token=token.replace(",","");}
        if(!NUMBER.matcher(token).matches())throw invalid();
        try{BigDecimal value=new BigDecimal(token).scaleByPowerOfTen(power).stripTrailingZeros();if(value.signum()<=0||value.precision()>128||value.scale()>12||value.scale() < -100)throw invalid();return Optional.of(new PayRequest(command,parts[1],value));}catch(NumberFormatException|ArithmeticException ex){throw invalid();}
    }
    private static IllegalArgumentException invalid(){return new IllegalArgumentException("Payment blocked: use an explicit positive amount, such as 1000, 1M or 1.5B.");}
    public String shortAmount(){String[] units={"T","B","M","K"};int[] powers={12,9,6,3};for(int i=0;i<units.length;i++){var unit=BigDecimal.TEN.pow(powers[i]);if(amount.compareTo(unit)>=0)return "$"+amount.divide(unit,2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()+units[i];}return "$"+amount.toPlainString();}
    public BigDecimal tax(){return PaymentTax.fee(amount);}
    public BigDecimal total(){return amount.add(tax());}
    public String fullAmount(){return format(amount);}
    public String fullTax(){return format(tax());}
    public String fullTotal(){return format(total());}
    private static String format(BigDecimal value){var format=new DecimalFormat("#,##0.############",DecimalFormatSymbols.getInstance(Locale.US));return "$"+format.format(value);}
}
