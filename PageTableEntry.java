public class PageTableEntry {
    private boolean validBit;
    private int frameNumber;

    public PageTableEntry() {
        this.validBit = false;
        this.frameNumber = -1;
    }

    public boolean isValid() {
        return validBit;
    }

    public void setValid(boolean validBit) {
        this.validBit = validBit;
    }

    public int getFrameNumber() {
        return frameNumber;
    }

    public void setFrameNumber(int frameNumber) {
        this.frameNumber = frameNumber;
    }
}

