import java.util.HashMap;
import java.util.Map;

public class TranslationLookasideBuffer {

    private final int capacity;
    private final Map<Integer, Integer> pageNumberToFrameNumber = new HashMap<>();
    private final Map<Integer, Long> lruCounterByPageNumber = new HashMap<>();
    private long usageCounter = 0L;

    public TranslationLookasideBuffer(int capacity) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("TLB capacity must be greater than zero.");
        }
        this.capacity = capacity;
    }

    public Integer lookup(int pageNumber) {
        Integer frameNumber = pageNumberToFrameNumber.get(pageNumber);
        if (frameNumber != null) {
            lruCounterByPageNumber.put(pageNumber, usageCounter++);
        }
        return frameNumber;
    }

    public void insertOrUpdate(int pageNumber, int frameNumber) {
        if (pageNumberToFrameNumber.containsKey(pageNumber)) {
            pageNumberToFrameNumber.put(pageNumber, frameNumber);
            lruCounterByPageNumber.put(pageNumber, usageCounter++);
            return;
        }

        if (pageNumberToFrameNumber.size() >= capacity) {
            evictPage();
        }

        pageNumberToFrameNumber.put(pageNumber, frameNumber);
        lruCounterByPageNumber.put(pageNumber, usageCounter++);
    }

    public void invalidatePage(int pageNumber) {
        if (pageNumberToFrameNumber.remove(pageNumber) != null) {
            lruCounterByPageNumber.remove(pageNumber);
        }
    }

    private void evictPage() {
        long oldestUsage = Long.MAX_VALUE;
        int selectedPageNumber = -1;
        for (Map.Entry<Integer, Long> entry : lruCounterByPageNumber.entrySet()) {
            if (entry.getValue() < oldestUsage) {
                oldestUsage = entry.getValue();
                selectedPageNumber = entry.getKey();
            }
        }
        if (selectedPageNumber < 0) {
            throw new IllegalStateException("Unable to evict a page from the TLB.");
        }
        lruCounterByPageNumber.remove(selectedPageNumber);
        pageNumberToFrameNumber.remove(selectedPageNumber);
    }
}

