import java.util.HashMap;
import java.util.Map;

public class LRUFrameReplacementPolicy {

    private final Map<Integer, Long> lastAccessCounterByFrame = new HashMap<>();
    private long usageCounter = 0L;

    public void onFrameAllocated(int frameNumber) {
        lastAccessCounterByFrame.put(frameNumber, usageCounter++);
    }

    public void onFrameAccess(int frameNumber) {
        lastAccessCounterByFrame.put(frameNumber, usageCounter++);
    }

    public int selectFrameToEvict() {
        if (lastAccessCounterByFrame.isEmpty()) {
            throw new IllegalStateException("No frames to evict. The free list might be empty.");
        }
        long oldestUsage = Long.MAX_VALUE;
        int selectedFrame = -1;
        for (Map.Entry<Integer, Long> entry : lastAccessCounterByFrame.entrySet()) {
            if (entry.getValue() < oldestUsage) {
                oldestUsage = entry.getValue();
                selectedFrame = entry.getKey();
            }
        }
        if (selectedFrame < 0) {
            throw new IllegalStateException("Unable to select a frame to evict using LRU policy.");
        }
        lastAccessCounterByFrame.remove(selectedFrame);
        return selectedFrame;
    }
}

