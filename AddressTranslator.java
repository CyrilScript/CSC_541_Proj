import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.RandomAccessFile;

public class AddressTranslator {

    private static final int PAGE_SIZE = 256;
    private static final int TOTAL_VIRTUAL_PAGES = 256;
    private static final int DEFAULT_PHYSICAL_FRAMES = 256;
    private static final int TLB_CAPACITY = 16;

    private static final String DEFAULT_BACKING_STORE_PATH = "BACKING_STORE.bin";

    public static void main(String[] args) {
        try {
            ParsedArguments parsedArguments = parseArguments(args);
            TranslationLookasideBuffer translationLookasideBuffer = null;
            if (parsedArguments.enableTlb) {
                translationLookasideBuffer = new TranslationLookasideBuffer(TLB_CAPACITY);
            }

            File addressesFile = new File(parsedArguments.addressesFilePath);
            validateFileExists(addressesFile, "addresses input file");

            File backingStoreFile = new File(parsedArguments.backingStoreFilePath);
            validateFileExists(backingStoreFile, "backing store file");

            try (BufferedReader addressReader = new BufferedReader(new FileReader(addressesFile));
                 RandomAccessFile backingStore = new RandomAccessFile(backingStoreFile, "r")) {

                VirtualMemoryManager virtualMemoryManager = new VirtualMemoryManager(
                        PAGE_SIZE,
                        TOTAL_VIRTUAL_PAGES,
                        parsedArguments.physicalFrameCount,
                        backingStore,
                        parsedArguments.enableTlb,
                        translationLookasideBuffer);

                processAddresses(addressReader, virtualMemoryManager);
                if (parsedArguments.printStatistics) {
                    printStatistics(virtualMemoryManager);
                }
                printPageTable(virtualMemoryManager.getPageTableEntriesSnapshot());
            }
        } catch (IllegalArgumentException exception) {
            System.err.println("Argument error: " + exception.getMessage());
            printUsage();
        } catch (IOException exception) {
            System.err.println("I/O error: " + exception.getMessage());
        }
    }

    private static void processAddresses(BufferedReader addressReader,
                                         VirtualMemoryManager virtualMemoryManager) throws IOException {
        String line;
        while ((line = addressReader.readLine()) != null) {
            String trimmedLine = line.trim();
            if (trimmedLine.isEmpty()) {
                continue;
            }
            int virtualAddress;
            try {
                virtualAddress = Integer.parseInt(trimmedLine);
            } catch (NumberFormatException numberFormatException) {
                throw new IllegalArgumentException("Encountered a non-integer virtual address: '" + trimmedLine + "'");
            }
            TranslationResult translationResult = virtualMemoryManager.translateAddress(virtualAddress);
            System.out.println("Virtual address: " + translationResult.getVirtualAddress()
                    + " Physical address: " + translationResult.getPhysicalAddress()
                    + " Value: " + translationResult.getValue());
        }
    }

    private static void printStatistics(VirtualMemoryManager virtualMemoryManager) {
        System.out.println();
        System.out.println("---- Translation Statistics ----");
        System.out.println("Page faults: " + virtualMemoryManager.getPageFaultCount());
        int translatedAddresses = virtualMemoryManager.getTranslatedAddressCount();
        if (translatedAddresses > 0) {
            double pageFaultRatePercentage = virtualMemoryManager.getPageFaultRate() * 100.0;
            System.out.printf("Page fault rate: %.4f%% (%d/%d)%n",
                    pageFaultRatePercentage,
                    virtualMemoryManager.getPageFaultCount(),
                    translatedAddresses);
        } else {
            System.out.println("Page fault rate: 0.0000% (0/0)");
        }
    }

    private static void printPageTable(PageTableEntry[] pageTableEntries) {
        System.out.println();
        System.out.println("---- Page Table (256 entries) ----");
        System.out.println("Page Number | Frame Number | Valid Bit");
        for (int pageNumber = 0; pageNumber < pageTableEntries.length; pageNumber++) {
            PageTableEntry entry = pageTableEntries[pageNumber];
            int validBit = entry.isValid() ? 1 : 0;
            System.out.printf("%11d | %12d | %9d%n",
                    pageNumber,
                    entry.getFrameNumber(),
                    validBit);
        }
    }

    private static void validateFileExists(File file, String description) {
        if (!file.exists()) {
            throw new IllegalArgumentException("The " + description + " '" + file.getPath() + "' does not exist.");
        }
        if (!file.isFile()) {
            throw new IllegalArgumentException("The " + description + " '" + file.getPath() + "' is not a file.");
        }
    }

    private static ParsedArguments parseArguments(String[] args) {
        if (args.length == 0) {
            throw new IllegalArgumentException("No arguments provided.");
        }

        ParsedArguments parsedArguments = new ParsedArguments();
        parsedArguments.addressesFilePath = args[0];
        parsedArguments.backingStoreFilePath = DEFAULT_BACKING_STORE_PATH;
        parsedArguments.physicalFrameCount = DEFAULT_PHYSICAL_FRAMES;
        parsedArguments.enableTlb = false;
        parsedArguments.printStatistics = false;

        for (int argumentIndex = 1; argumentIndex < args.length; argumentIndex++) {
            String argument = args[argumentIndex];
            if (!argument.startsWith("--")) {
                throw new IllegalArgumentException("Unrecognized argument: " + argument);
            }
            if (argument.equals("--frames")) {
                continue;
            }
            if (argument.startsWith("--frames=")) {
                String value = argument.substring("--frames=".length());
                parsedArguments.physicalFrameCount = parsePositiveInteger(value, "frames");
                if (parsedArguments.physicalFrameCount <= 0
                        || parsedArguments.physicalFrameCount > TOTAL_VIRTUAL_PAGES) {
                    throw new IllegalArgumentException("Physical frames must be in the range 1.."
                            + TOTAL_VIRTUAL_PAGES + ".");
                }
            } else if (argument.equals("--enable-tlb")) {
                parsedArguments.enableTlb = true;
            } else if (argument.equals("--disable-tlb")) {
                parsedArguments.enableTlb = false;
            } else if (argument.startsWith("--backing-store=")) {
                parsedArguments.backingStoreFilePath = argument.substring("--backing-store=".length());
            } else if (argument.equals("--printStatistics")) {
                parsedArguments.printStatistics = true;
            } else {
                throw new IllegalArgumentException("Unknown option: " + argument);
            }
        }

        return parsedArguments;
    }

    private static int parsePositiveInteger(String input, String description) {
        try {
            return Integer.parseInt(input);
        } catch (NumberFormatException numberFormatException) {
            throw new IllegalArgumentException("Unable to parse " + description + " value: " + input);
        }
    }

    private static void printUsage() {
        System.out.println("Usage: java AddressTranslator <addresses_file> [options]");
        System.out.println("Options:"); //Optional
        System.out.println("  --frames=<count>. Number of physical frames (default 256).");
        //Our example: java AddressTranslator --frames=128 Input.txt
}

    private static final class ParsedArguments {
        private String addressesFilePath;
        private String backingStoreFilePath;
        private int physicalFrameCount;
        private boolean enableTlb;
        private boolean printStatistics;
    }
}
