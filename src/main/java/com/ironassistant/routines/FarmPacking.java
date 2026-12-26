package com.ironassistant.routines;

import com.ironassistant.model.AccountSnapshot;
import com.ironassistant.model.ItemStackSnapshot;
import java.util.*;

/** Detached bank checklist. Never treat a cached container as a carried item. */
public final class FarmPacking
{
    /** Capture each container once. A trip search can price several prefixes against the same counts. */
    public static final class Stock
    {
        private final Map<String,Integer> carried=new HashMap<>(), notes=new HashMap<>(),
            bank=new HashMap<>(), group=new HashMap<>();
        private final int openSlots;
        private final boolean missingBank;

        public Stock(AccountSnapshot a)
        {
            List<ItemStackSnapshot> bag=a.inventory;
            openSlots=Math.max(0,28-(bag==null ? 0 : bag.size()));
            missingBank=a.bank==null;
            add(bag,carried,notes);
            add(a.equipment,carried,null);
            if (a.bank!=null) add(a.bank.items,bank,null);
            if (a.groupStorage!=null) add(a.groupStorage.items,group,null);
        }

        private static void add(List<ItemStackSnapshot> items,Map<String,Integer> stock,Map<String,Integer> noted)
        {
            if (items==null) return;
            for (ItemStackSnapshot item:items)
            {
                if (item==null || item.quantity<=0) continue;
                Map<String,Integer> target=item.noted ? noted : stock;
                if (target!=null) target.merge(normalize(item.name),item.quantity,
                    (a,b)->(int)Math.min(Integer.MAX_VALUE,(long)a+b));
            }
        }

        public int owned(String name)
        {
            String key=normalize(name);
            return (int)Math.min(Integer.MAX_VALUE,(long)carried.getOrDefault(key,0)
                +bank.getOrDefault(key,0)+group.getOrDefault(key,0));
        }

        public int payment(String name)
        {
            return (int)Math.min(Integer.MAX_VALUE,(long)owned(name)+notes.getOrDefault(normalize(name),0));
        }

        public FarmingRunPrepItem item(String name,String key,int quantity,boolean required,String note)
        {
            return new FarmingRunPrepItem(name,key,quantity,owned(key),required,note);
        }
    }

    public static final class Line
    {
        public final String name, key;
        public final boolean required, payment, check, held;
        public final int needed, packed, bank, group;
        private final List<String> matches;
        private final boolean notedPayment;

        private Line(FarmingRunPrepItem item, Stock stock)
        {
            key=normalize(item.getMatcher());
            name=item.getName();
            required=item.isRequired();
            payment=item.getNote().startsWith("Optional protection");
            boolean compost=key.equals("compost");
            matches=compost ? List.of("compost","supercompost","ultracompost","bottomless compost bucket")
                : key.equals("secateurs") ? List.of("secateurs","magic secateurs")
                : key.equals("skills necklace") ? List.of("skills necklace(1)","skills necklace(2)","skills necklace(3)",
                    "skills necklace(4)","skills necklace(5)","skills necklace(6)") : List.of(key);
            int notes=payment ? count(stock.notes) : 0;
            notedPayment=notes>0;
            needed=item.getNeeded();
            packed=(int)Math.min(Integer.MAX_VALUE,(long)count(stock.carried)+notes);
            String bucket="bottomless compost bucket";
            check=compost && packed<needed && stock.carried.containsKey(bucket);
            sourceMissing=stock.missingBank;
            bucketSource=compost && stock.bank.containsKey(bucket) ? "Bank" :
                compost && stock.group.containsKey(bucket) ? "Group" : null;
            held=packed>=needed || check;
            bank=count(stock.bank);
            group=count(stock.group);
        }

        private int count(Map<String,Integer> source)
        {
            long n=0;
            for (String match:matches)
                if (!match.equals("bottomless compost bucket")) n+=source.getOrDefault(match,0);
            return (int)Math.min(Integer.MAX_VALUE,n);
        }

        public String label()
        {
            if (check) return "Bucket · check "+(needed-packed)+" charges";
            if (held) return "Packed  "+needed+" / "+needed;
            int left=needed-packed;
            String prefix=packed+" / "+needed+"   ·   ";
            if (bucketSource!=null && (bank<left || left>1)) return prefix+bucketSource+": check bucket";
            if (bank>=left) return prefix+"Bank: take "+left;
            if (bank+group>=left) return prefix+(bank>0 ? "Bank "+bank+" + " : "")+"Group "+(left-bank);
            if (sourceMissing) return prefix+"Check storage";
            return prefix+"Short "+(left-bank-group);
        }

        private final String bucketSource;
        private final boolean sourceMissing;

        // A gardener payment can share one note stack; loose fruit already occupies real slots.
        int paymentSlots() { return payment && !held && !notedPayment ? 1 : 0; }

        int extraSlots()
        {
            if (!required || held) return 0;
            if (key.endsWith(" seed") || key.endsWith(" spore") || key.equals("coins")) return packed>0 ? 0 : 1;
            if (bucketSource!=null && (bank<needed-packed || needed-packed>1)) return 1;
            return needed-packed;
        }
    }

    public final List<Line> lines;
    public final List<String> highlights;
    public final int openSlots, extraSlots, paymentSlots, required, complete, checks, optionalShort;
    public final boolean unknown;
    public final String signature;

    public FarmPacking(FarmingRunPrep prep, AccountSnapshot a)
    {
        this(prep,new Stock(a));
    }

    FarmPacking(FarmingRunPrep prep, Stock stock)
    {
        Map<String,FarmingRunPrepItem> rows=new LinkedHashMap<>();
        boolean uncertain=false;
        for (FarmingRunPrepItem item:prep.getItems())
        {
            if (item.getNeeded()==0 || item.getName().startsWith("Save for contract:") && !item.isRequired()) continue;
            if (item.getName().startsWith("More ") || item.getMatcher().isBlank())
            {
                uncertain|=item.isRequired();
                continue;
            }
            String key=normalize(item.getMatcher());
            FarmingRunPrepItem prev=rows.get(key);
            if (prev==null) rows.put(key,item);
            else rows.put(key,new FarmingRunPrepItem(item.getMatcher(),key,prev.getNeeded()+item.getNeeded(),0,
                prev.isRequired() || item.isRequired(),prev.getNote()));
        }
        List<Line> detail=new ArrayList<>();
        Set<String> highlight=new LinkedHashSet<>();
        int need=0, done=0, manual=0, slots=0, shortage=0;
        StringBuilder signature=new StringBuilder();
        for (FarmingRunPrepItem item:rows.values())
        {
            Line line=new Line(item,stock);
            detail.add(line);
            if (line.required)
            {
                need++;
                if (line.held) done++;
                if (line.check) manual++;
                if (!line.held) highlight.addAll(line.matches);
                slots+=line.extraSlots();
            }
            else if (line.payment && !line.held) shortage++;
            signature.append(line.name).append(':').append(line.label()).append(':').append(line.bank).append(':').append(line.group).append(':').append(line.required).append('|');
        }
        paymentSlots=detail.stream().mapToInt(Line::paymentSlots).sum();
        openSlots=stock.openSlots;
        lines=Collections.unmodifiableList(detail);
        highlights=List.copyOf(highlight);
        required=need; complete=done; checks=manual; extraSlots=slots; optionalShort=shortage;
        unknown=uncertain;
        this.signature=signature.append(paymentSlots).toString();
    }

    public boolean ready() { return !unknown && required>0 && required==complete && checks==0; }

    public String protectionNote()
    {
        if (optionalShort==1)
            for (Line l:lines) if (l.payment && !l.held)
                return "Optional: "+(l.needed-l.packed)+" × "+l.name;
        return "Protection · "+optionalShort+" items to pack";
    }

    public String summary()
    {
        if (unknown) return "Check seeds or special tools";
        if (required==0) return "Check tools for this stop";
        if (ready()) return "Packed · "+openSlots+" slots free";
        if (complete==required) return "Check bucket charges";
        if (extraSlots>openSlots) return "Free ~"+(extraSlots-openSlots)+" more slots";
        return complete+" / "+required+" packed · ~"+extraSlots+" slots needed";
    }

    public static String normalize(String name)
    {
        return name==null ? "" : name.toLowerCase(Locale.ROOT).trim();
    }
}
