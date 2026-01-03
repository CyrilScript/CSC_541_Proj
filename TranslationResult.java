public class TranslationResult {
    private final int virtualAddress;
    private final int physicalAddress;
    private final byte value;
    private final boolean pageFaultOccurred;
    private final boolean tlbHitOccurred;

    public TranslationResult(int virtualAddress,
                             int physicalAddress,
                             byte value,
                             boolean pageFaultOccurred,
                             boolean tlbHitOccurred) {
        this.virtualAddress = virtualAddress;
        this.physicalAddress = physicalAddress;
        this.value = value;
        this.pageFaultOccurred = pageFaultOccurred;
        this.tlbHitOccurred = tlbHitOccurred;
    }

    public int getVirtualAddress() {
        return virtualAddress;
    }

    public int getPhysicalAddress() {
        return physicalAddress;
    }

    public byte getValue() {
        return value;
    }

    public boolean didPageFaultOccur() {
        return pageFaultOccurred;
    }

    public boolean didTlbHitOccur() {
        return tlbHitOccurred;
    }
}

