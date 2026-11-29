package dev.dsmp.economy.payguard;

import java.util.Optional;

/** A request-specific, connection-bound, one-shot approval using a monotonic clock. */
public final class PaymentGate {
    public static final long WAIT_NANOS=3_000_000_000L;
    public record Pending(PayRequest request,Object context,long openedAt) {
        public long elapsed(long now){return Math.max(0,now-openedAt);}
        public int secondsRemaining(long now){return (int)Math.max(0,(WAIT_NANOS-Math.min(WAIT_NANOS,elapsed(now))+999_999_999L)/1_000_000_000L);}
        public double progress(long now){return Math.min(1,elapsed(now)/(double)WAIT_NANOS);}
    }
    private Pending pending;private String release;private Object releaseContext;
    public Pending pending(){return pending;}
    public Pending begin(PayRequest request,Object context,long now){if(context==null||!request.requiresConfirmation())throw new IllegalArgumentException("Payment cannot be queued for approval.");return pending=new Pending(request,context,now);}
    public Pending startReview(Pending candidate,long now){if(candidate==null||candidate!=pending)throw new IllegalArgumentException("Payment request is no longer current.");return pending=new Pending(candidate.request,candidate.context,now);}
    public boolean current(Pending candidate,Object context){return candidate!=null&&pending==candidate&&candidate.context==context&&context!=null;}
    public Optional<String> approve(Pending candidate,Object context,long now){if(!current(candidate,context)){cancel(candidate);return Optional.empty();}if(candidate.secondsRemaining(now)>0)return Optional.empty();pending=null;return Optional.of(candidate.request.command());}
    public boolean send(Pending candidate,Object context,long now,java.util.function.Consumer<String> sender){var approved=approve(candidate,context,now);if(approved.isEmpty())return false;release=approved.get();releaseContext=context;try{sender.accept(approved.get());return true;}finally{release=null;releaseContext=null;}}
    public boolean consumeRelease(String command,Object context){if(release==null||!release.equals(command)||releaseContext!=context)return false;release=null;releaseContext=null;return true;}
    public void cancel(Pending candidate){if(candidate!=null&&candidate==pending)pending=null;}
    public void clear(){pending=null;release=null;releaseContext=null;}
}
