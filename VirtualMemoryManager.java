import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

public class VirtualMemoryManager {

    private final int pageSize;
    private final int totalVirtualPages;
    private final int physicalFrameCount;
    private final RandomAccessFile backingStore;
    private final LRUFrameReplacementPolicy frameReplacementPolicy;
    private final boolean tlbEnabled;
    private final TranslationLookasideBuffer translationLookasideBuffer;

    private final byte[] physicalMemory;
    private final PageTableEntry[] pageTableEntries;
    private final int[] frameNumberToVirtualPageNumber;
    private final Deque<Integer> freeFrameNumbers;

    private int translatedAddressCount = 0;
    private int pageFaultCount = 0;
    private int tlbHitCount = 0;
    private int tlbLookupCount = 0;
    private int frameReplacementCount = 0;

    public VirtualMemoryManager(int pageSize,
                                int totalVirtualPages,
                                int physicalFrameCount,
                                RandomAccessFile backingStore,
                                boolean tlbEnabled,
                                TranslationLookasideBuffer translationLookasideBuffer) {
        this.pageSize = pageSize;
        this.totalVirtualPages = totalVirtualPages;
        this.physicalFrameCount = physicalFrameCount;
        this.backingStore = backingStore;
        this.frameReplacementPolicy = new LRUFrameReplacementPolicy();
        this.tlbEnabled = tlbEnabled;
        this.translationLookasideBuffer = translationLookasideBuffer;

        this.physicalMemory = new byte[physicalFrameCount * pageSize];
        this.pageTableEntries = new PageTableEntry[totalVirtualPages];
        for (int pageIndex = 0; pageIndex < totalVirtualPages; pageIndex++) {
            pageTableEntries[pageIndex] = new PageTableEntry();
        }

        this.frameNumberToVirtualPageNumber = new int[physicalFrameCount];
        Arrays.fill(frameNumberToVirtualPageNumber, -1);

        this.freeFrameNumbers = new ArrayDeque<>();
        for (int frameIndex = 0; frameIndex < physicalFrameCount; frameIndex++) {
            freeFrameNumbers.addLast(frameIndex);
        }
    }

    public TranslationResult translateAddress(int logicalAddress) throws IOException {
        if (logicalAddress < 0 || logicalAddress >= pageSize * totalVirtualPages) {
            throw new IllegalArgumentException(
                    "Logical address " + logicalAddress + " is outside of the virtual address space (0.."
                            + (pageSize * totalVirtualPages - 1) + ").");
        }

        int virtualPageNumber = logicalAddress / pageSize;
        int offsetWithinPage = logicalAddress % pageSize;

        boolean tlbHitOccurred = false;
        boolean pageFaultOccurred = false;
        int frameNumber = -1;

        if (tlbEnabled) {
            tlbLookupCount++;
            Integer cachedFrameNumber = translationLookasideBuffer.lookup(virtualPageNumber);
            if (cachedFrameNumber != null) {
                tlbHitCount++;
                tlbHitOccurred = true;
                frameNumber = cachedFrameNumber;
            }
        }

        if (frameNumber < 0) {
            PageTableEntry pageTableEntry = pageTableEntries[virtualPageNumber];
            if (!pageTableEntry.isValid()) {
                pageFaultCount++;
                pageFaultOccurred = true;
                frameNumber = obtainFrameForPage(virtualPageNumber);
            } else {
                frameNumber = pageTableEntry.getFrameNumber();
            }
            if (tlbEnabled) {
                translationLookasideBuffer.insertOrUpdate(virtualPageNumber, frameNumber);
            }
        }

        frameReplacementPolicy.onFrameAccess(frameNumber);

        int physicalAddress = frameNumber * pageSize + offsetWithinPage;
        byte value = physicalMemory[physicalAddress];

        translatedAddressCount++;

        return new TranslationResult(
                logicalAddress,
                physicalAddress,
                value,
                pageFaultOccurred,
                tlbHitOccurred);
    }

    private int obtainFrameForPage(int virtualPageNumber) throws IOException {
        int frameNumber;
        if (!freeFrameNumbers.isEmpty()) {
            frameNumber = freeFrameNumbers.removeFirst();
        } else {
            frameNumber = frameReplacementPolicy.selectFrameToEvict();
            frameReplacementCount++;
            int victimVirtualPageNumber = frameNumberToVirtualPageNumber[frameNumber];
            if (victimVirtualPageNumber >= 0) {
                PageTableEntry victimEntry = pageTableEntries[victimVirtualPageNumber];
                victimEntry.setValid(false);
                victimEntry.setFrameNumber(-1);
                if (tlbEnabled) {
                    translationLookasideBuffer.invalidatePage(victimVirtualPageNumber);
                }
            }
        }

        frameReplacementPolicy.onFrameAllocated(frameNumber);

        long backingStorePosition = (long) virtualPageNumber * pageSize;
        backingStore.seek(backingStorePosition);
        backingStore.readFully(physicalMemory, frameNumber * pageSize, pageSize);

        PageTableEntry currentEntry = pageTableEntries[virtualPageNumber];
        currentEntry.setValid(true);
        currentEntry.setFrameNumber(frameNumber);
        frameNumberToVirtualPageNumber[frameNumber] = virtualPageNumber;

        return frameNumber;
    }

    public PageTableEntry[] getPageTableEntriesSnapshot() {
        PageTableEntry[] snapshot = new PageTableEntry[pageTableEntries.length];
        for (int index = 0; index < pageTableEntries.length; index++) {
            PageTableEntry entry = pageTableEntries[index];
            PageTableEntry copy = new PageTableEntry();
            copy.setValid(entry.isValid());
            copy.setFrameNumber(entry.getFrameNumber());
            snapshot[index] = copy;
        }
        return snapshot;
    }

    public int getTranslatedAddressCount() {
        return translatedAddressCount;
    }

    public int getPageFaultCount() {
        return pageFaultCount;
    }

    public double getPageFaultRate() {
        if (translatedAddressCount == 0) {
            return 0.0;
        }
        return (double) pageFaultCount / translatedAddressCount;
    }

    public int getTlbHitCount() {
        return tlbHitCount;
    }

    public int getTlbLookupCount() {
        return tlbLookupCount;
    }

    public double getTlbHitRate() {
        if (!tlbEnabled || tlbLookupCount == 0) {
            return 0.0;
        }
        return (double) tlbHitCount / tlbLookupCount;
    }

    public boolean isTlbEnabled() {
        return tlbEnabled;
    }

    public int getFrameReplacementCount() {
        return frameReplacementCount;
    }

    public int getPhysicalFrameCount() {
        return physicalFrameCount;
    }

    public int getPageSize() {
        return pageSize;
    }
}

