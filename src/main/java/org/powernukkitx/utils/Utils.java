package org.powernukkitx.utils;

import org.powernukkitx.block.Block;
import org.powernukkitx.level.Level;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.math.Vector3;
import com.google.gson.Gson;
import io.netty.buffer.ByteBuf;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;

import java.io.*;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.reflect.Array;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * @author MagicDroidX (Nukkit Project)
 */
@Slf4j
public class Utils {
    public static final Gson GSON = new Gson();
    public static final Integer[] EMPTY_INTEGERS = new Integer[0];


    public static final SplittableRandom random = new SplittableRandom();


    public static void safeWrite(File currentFile, Consumer<File> operation) throws IOException {
        File parent = currentFile.getParentFile();
        File newFile = new File(parent, currentFile.getName() + "_new");
        File oldFile = new File(parent, currentFile.getName() + "_old");
        File olderFile = new File(parent, currentFile.getName() + "_older");

        if (olderFile.isFile() && !olderFile.delete()) {
            log.error("Could not delete the file {}", olderFile.getAbsolutePath());
        }

        if (newFile.isFile() && !newFile.delete()) {
            log.error("Could not delete the file {}", newFile.getAbsolutePath());
        }

        try {
            operation.accept(newFile);
        } catch (Exception e) {
            throw new IOException(e);
        }

        if (oldFile.isFile()) {
            if (olderFile.isFile()) {
                try {
                    Utils.copyFile(oldFile, olderFile);
                } catch (IOException e) {
                    log.error("Could not copy {} to {} during safeWrite rotation", oldFile.getAbsolutePath(), olderFile.getAbsolutePath(), e);
                }
            } else if (!oldFile.renameTo(olderFile)) {
                throw new IOException("Could not rename the " + oldFile + " to " + olderFile);
            }
        }

        if (currentFile.isFile() && !currentFile.renameTo(oldFile)) {
            throw new IOException("Could not rename the " + currentFile + " to " + oldFile);
        }

        if (!newFile.renameTo(currentFile)) {
            throw new IOException("Could not rename the " + newFile + " to " + currentFile);
        }
    }

    public static void writeFile(String fileName, String content) throws IOException {
        writeFile(fileName, new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }

    public static void writeFile(String fileName, InputStream content) throws IOException {
        writeFile(new File(fileName), content);
    }

    public static void writeFile(File file, String content) throws IOException {
        writeFile(file, new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)));
    }

    public static void writeFile(File file, InputStream content) throws IOException {
        if (content == null) {
            throw new IllegalArgumentException("content must not be null");
        }
        if (!file.exists()) {
            file.createNewFile();
        }
        try (content; OutputStream stream = Files.newOutputStream(file.toPath())) {
            byte[] buffer = new byte[1024];
            int length;
            while ((length = content.read(buffer)) != -1) {
                stream.write(buffer, 0, length);
            }
        }
    }

    public static String readFile(File file) throws IOException {
        if (!file.exists() || file.isDirectory()) {
            throw new FileNotFoundException();
        }
        return readFile(Files.newInputStream(file.toPath()));
    }

    public static String readFile(String filename) throws IOException {
        File file = new File(filename);
        if (!file.exists() || file.isDirectory()) {
            throw new FileNotFoundException();
        }
        return readFile(Files.newInputStream(file.toPath()));
    }

    public static String readFile(InputStream inputStream) throws IOException {
        return readFile(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
    }

    private static String readFile(Reader reader) throws IOException {
        try (BufferedReader br = new BufferedReader(reader)) {
            String temp;
            StringBuilder stringBuilder = new StringBuilder();
            temp = br.readLine();
            while (temp != null) {
                if (stringBuilder.length() != 0) {
                    stringBuilder.append("\n");
                }
                stringBuilder.append(temp);
                temp = br.readLine();
            }
            return stringBuilder.toString();
        }
    }

    public static void copyFile(File from, File to) throws IOException {
        if (!from.exists()) {
            throw new FileNotFoundException();
        }
        if (from.isDirectory() || to.isDirectory()) {
            throw new FileNotFoundException();
        }

        Files.copy(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    public static String getAllThreadDumps() {
        ThreadInfo[] threads = ManagementFactory.getThreadMXBean().dumpAllThreads(true, true);
        StringBuilder builder = new StringBuilder();
        for (ThreadInfo info : threads) {
            builder.append('\n').append(info);
        }
        return builder.toString();
    }

    public static String getExceptionMessage(Throwable e) {
        StringWriter stringWriter = new StringWriter();
        try (PrintWriter printWriter = new PrintWriter(stringWriter)) {
            e.printStackTrace(printWriter);
            printWriter.flush();
        }
        return stringWriter.toString();
    }

    public static UUID dataToUUID(String... params) {
        StringBuilder builder = new StringBuilder();
        for (String param : params) {
            builder.append(param);
        }
        return UUID.nameUUIDFromBytes(builder.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static UUID dataToUUID(byte[]... params) {
        ByteArrayOutputStream stream = new ByteArrayOutputStream();
        for (byte[] param : params) {
            try {
                stream.write(param);
            } catch (IOException e) {
                break;
            }
        }
        return UUID.nameUUIDFromBytes(stream.toByteArray());
    }

    public static String rtrim(String s, char character) {
        int i = s.length() - 1;
        while (i >= 0 && (s.charAt(i)) == character) {
            i--;
        }
        return s.substring(0, i + 1);
    }

    public static boolean isByteArrayEmpty(final byte[] array) {
        //noinspection ForLoopReplaceableByForEach
        for (int i = 0, len = array.length; i < len; ++i) {
            if (array[i] != 0) {
                return false;
            }
        }
        return true;
    }

    public static long toRGB(byte r, byte g, byte b, byte a) {
        long result = (int) r & 0xff;
        result |= ((int) g & 0xff) << 8;
        result |= ((int) b & 0xff) << 16;
        result |= (long) ((int) a & 0xff) << 24;
        return result & 0xFFFFFFFFL;
    }

    public static long toABGR(int argb) {
        long result = argb & 0xFF00FF00L;
        result |= ((long) argb << 16) & 0x00FF0000L; // B to R
        result |= (argb >>> 16) & 0xFFL; // R to B
        return result & 0xFFFFFFFFL;
    }

    public static Object[][] splitArray(Object[] arrayToSplit, int chunkSize) {
        if (chunkSize <= 0) {
            return null;
        }

        int rest = arrayToSplit.length % chunkSize;
        int chunks = arrayToSplit.length / chunkSize + (rest > 0 ? 1 : 0);

        Object[][] arrays = new Object[chunks][];
        for (int i = 0; i < (rest > 0 ? chunks - 1 : chunks); i++) {
            arrays[i] = Arrays.copyOfRange(arrayToSplit, i * chunkSize, i * chunkSize + chunkSize);
        }
        if (rest > 0) {
            arrays[chunks - 1] = Arrays.copyOfRange(arrayToSplit, (chunks - 1) * chunkSize, (chunks - 1) * chunkSize + rest);
        }
        return arrays;
    }

    public static <T> void reverseArray(T[] data) {
        reverseArray(data, false);
    }

    @SuppressWarnings("unchecked")
    public static <T> T[] concatArray(T[]... arrays) {
        ArrayList<T> list = new ArrayList<>();
        for (T[] array : arrays) {
            list.addAll(Arrays.asList(array));
        }
        if (list.isEmpty()) {
            return (T[]) new Object[0];
        }
        T[] output = (T[]) Array.newInstance(list.getFirst().getClass(), list.size());
        for (int i = 0; i < list.size(); i++){
            output[i] = list.get(i);
        }
        return output;
    }

    public static <T> T[] reverseArray(T[] array, boolean copy) {
        T[] data = array;

        if (copy) {
            data = Arrays.copyOf(array, array.length);
        }

        for (int left = 0, right = data.length - 1; left < right; left++, right--) {
            // swap the values at the left and right indices
            T temp = data[left];
            data[left] = data[right];
            data[right] = temp;
        }

        return data;
    }

    public static <T> T[][] clone2dArray(T[][] array) {
        T[][] newArray = Arrays.copyOf(array, array.length);

        for (int i = 0; i < array.length; i++) {
            newArray[i] = Arrays.copyOf(array[i], array[i].length);
        }

        return newArray;
    }

    public static <T, U, V> Map<U, V> getOrCreate(Map<T, Map<U, V>> map, T key) {
        Map<U, V> existing = map.get(key);
        if (existing == null) {
            ConcurrentHashMap<U, V> toPut = new ConcurrentHashMap<>();
            existing = map.putIfAbsent(key, toPut);
            if (existing == null) {
                existing = toPut;
            }
        }
        return existing;
    }

    public static <T, U, V extends U> U getOrCreate(Map<T, U> map, Class<V> clazz, T key) {
        U existing = map.get(key);
        if (existing != null) {
            return existing;
        }
        try {
            U toPut = clazz.getDeclaredConstructor().newInstance();
            existing = map.putIfAbsent(key, toPut);
            if (existing == null) {
                return toPut;
            }
            return existing;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static <T, U> U getOrCreate(Map<T, U> map, T key, java.util.function.Supplier<? extends U> supplier) {
        U existing = map.get(key);
        if (existing != null) {
            return existing;
        }
        U toPut = supplier.get();
        existing = map.putIfAbsent(key, toPut);
        if (existing == null) {
            return toPut;
        }
        return existing;
    }

    public static int toInt(Object number) {
        if (number instanceof Integer) {
            return (Integer) number;
        }

        return (int) Math.round((double) number);
    }

    public static byte[] parseHexBinary(String s) {
        final int len = s.length();

        // "111" is not a valid hex encoding.
        if (len % 2 != 0)
            throw new IllegalArgumentException("hexBinary needs to be even-length: " + s);

        byte[] out = new byte[len / 2];

        for (int i = 0; i < len; i += 2) {
            int h = hexToBin(s.charAt(i));
            int l = hexToBin(s.charAt(i + 1));
            if (h == -1 || l == -1)
                throw new IllegalArgumentException("contains illegal character for hexBinary: " + s);

            out[i / 2] = (byte) (h * 16 + l);
        }

        return out;
    }

    private static int hexToBin(char ch) {
        if ('0' <= ch && ch <= '9') return ch - '0';
        if ('A' <= ch && ch <= 'F') return ch - 'A' + 10;
        if ('a' <= ch && ch <= 'f') return ch - 'a' + 10;
        return -1;
    }

    public static byte[] intToLittleEndian(int value) {
        return new byte[]{
                (byte) value,
                (byte) (value >>> 8),
                (byte) (value >>> 16),
                (byte) (value >>> 24)
        };
    }

    /**
     * Returns how many threads a pool that can keep every core busy should get. The network, compute
     * and pathfinding pools each saturate the machine under load, and without a spare core the main
     * tick thread waits for a time slice behind them, so when levels tick on the main thread they get
     * one fewer than the available processors on machines with more than two. With level threads
     * there is no single tick thread to keep a core for, and they get the processor count.
     *
     * @param levelThreadMode whether levels tick on their own threads, see {@code level-settings.levelThread}
     * @return the thread count, at least 1
     */
    public static int backgroundPoolThreads(boolean levelThreadMode) {
        final int processors = Runtime.getRuntime().availableProcessors();
        return !levelThreadMode && processors > 2 ? processors - 1 : processors;
    }

    /**
     * Return a random number between the minimum (inclusive) and maximum (inclusive).
     *
     * @param min the min
     * @param max the max
     * @return the int
     */
    public static int rand(int min, int max) {
        if (min == max) {
            return max;
        }
        return random.nextInt(max + 1 - min) + min;
    }

    public static float rand(float min, float max) {
        if (min == max) {
            return max;
        }
        return min + random.nextFloat() * (max - min);
    }

    public static double rand(double min, double max) {
        if (min == max) {
            return max;
        }
        return min + random.nextDouble() * (max - min);
    }

    public static boolean rand() {
        return random.nextBoolean();
    }

    /**
     * A way to tell the java compiler to do not replace the users of a {@code public static final int} constant
     * with the value defined in it, forcing the JVM to get the value directly from the class, preventing
     * binary incompatible changes.
     *
     * @param value The value to be assigned to the field.
     * @return The same value that was passed as parameter
     */
    public static int dynamic(int value) {
        return value;
    }

    /**
     * A way to tell the java compiler to do not replace the users of a {@code public static final} constant
     * with the value defined in it, forcing the JVM to get the value directly from the class, preventing
     * binary incompatible changes.
     *
     * @param value The value to be assigned to the field.
     * @return The same value that was passed as parameter
     */
    public static <T> T dynamic(T value) {
        return value;
    }

    public static void zipFolder(Path sourceFolderPath, Path zipPath) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(zipPath))) {
            Files.walkFileTree(sourceFolderPath, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                    zos.putNextEntry(new ZipEntry(sourceFolderPath.relativize(file).toString()));
                    Files.copy(file, zos);
                    zos.closeEntry();
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }

    public static boolean isInteger(String str) {
        if (str == null) {
            return false;
        }
        int length = str.length();
        if (length == 0) {
            return false;
        }
        int i = 0;
        if (str.charAt(0) == '-') {
            if (length == 1) {
                return false;
            }
            i = 1;
        }
        for (; i < length; i++) {
            char c = str.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return true;
    }

    // Used for commands /fill, /clone and so on
    // TODO: using other methods instead of this one

    @FunctionalInterface
    public interface Int3Consumer {
        void accept(int x, int y, int z);
    }

    @FunctionalInterface
    public interface Int3Predicate {
        boolean test(int x, int y, int z);
    }

    private static int[] getBlockBounds(AxisAlignedBB bb, boolean ceilMax) {
        int minX = NukkitMath.floorDouble(Math.min(bb.getMinX(), bb.getMaxX()));
        int minY = NukkitMath.floorDouble(Math.min(bb.getMinY(), bb.getMaxY()));
        int minZ = NukkitMath.floorDouble(Math.min(bb.getMinZ(), bb.getMaxZ()));
        double maxXVal = Math.max(bb.getMinX(), bb.getMaxX());
        double maxYVal = Math.max(bb.getMinY(), bb.getMaxY());
        double maxZVal = Math.max(bb.getMinZ(), bb.getMaxZ());
        int maxX = ceilMax ? NukkitMath.ceilDouble(maxXVal) : NukkitMath.floorDouble(maxXVal);
        int maxY = ceilMax ? NukkitMath.ceilDouble(maxYVal) : NukkitMath.floorDouble(maxYVal);
        int maxZ = ceilMax ? NukkitMath.ceilDouble(maxZVal) : NukkitMath.floorDouble(maxZVal);
        return new int[]{minX, minY, minZ, maxX, maxY, maxZ};
    }

    public static void forEachBlockPos(AxisAlignedBB bb, boolean ceilMax, Int3Consumer consumer) {
        int[] bounds = getBlockBounds(bb, ceilMax);
        int minX = bounds[0];
        int minY = bounds[1];
        int minZ = bounds[2];
        int maxX = bounds[3];
        int maxY = bounds[4];
        int maxZ = bounds[5];
        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    consumer.accept(x, y, z);
                }
            }
        }
    }

    public static boolean anyBlockPos(AxisAlignedBB bb, boolean ceilMax, Int3Predicate predicate) {
        int[] bounds = getBlockBounds(bb, ceilMax);
        int minX = bounds[0];
        int minY = bounds[1];
        int minZ = bounds[2];
        int maxX = bounds[3];
        int maxY = bounds[4];
        int maxZ = bounds[5];
        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    if (predicate.test(x, y, z)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }


    public static Block[] getLevelBlocks(Level level, AxisAlignedBB bb) {
        List<Block> blocks = new ArrayList<>();
        Vector3 vec = new Vector3();

        forEachBlockPos(bb, false, (x, y, z) -> blocks.add(level.getBlock(vec.setComponents(x, y, z), false)));

        return blocks.toArray(Block.EMPTY_ARRAY);
    }

    public static final int ACCORDING_X_OBTAIN_Y = 0;


    public static final int ACCORDING_Y_OBTAIN_X = 1;


    public static double calLinearFunction(Vector3 pos1, Vector3 pos2, double element, int type) {
        if (pos1.getFloorY() != pos2.getFloorY()) return Double.MAX_VALUE;
        if (pos1.getX() == pos2.getX()) {
            if (type == ACCORDING_Y_OBTAIN_X) return pos1.getX();
            else return Double.MAX_VALUE;
        } else if (pos1.getZ() == pos2.getZ()) {
            if (type == ACCORDING_X_OBTAIN_Y) return pos1.getZ();
            else return Double.MAX_VALUE;
        } else {
            if (type == ACCORDING_X_OBTAIN_Y) {
                return (element - pos1.getX()) * (pos1.getZ() - pos2.getZ()) / (pos1.getX() - pos2.getX()) + pos1.getZ();
            } else {
                return (element - pos1.getZ()) * (pos1.getX() - pos2.getX()) / (pos1.getZ() - pos2.getZ()) + pos1.getX();
            }
        }
    }

    public static boolean hasCollisionBlocks(Level level, AxisAlignedBB bb) {
        return anyBlockPos(bb, true, (x, y, z) -> {
            Block block = level.getBlock(x, y, z, false);
            return block != null && !block.canPassThrough() && block.collidesWithBB(bb);
        });
    }

    public static boolean hasCollisionTickCachedBlocks(Level level, AxisAlignedBB bb) {
        return anyBlockPos(bb, true, (x, y, z) -> {
            Block block = level.getTickCachedBlock(x, y, z, false);
            return block != null && block.collidesWithBB(bb) && !block.canPassThrough();
        });
    }

    /**
     * @return 0 if no collision, else a byte in the format of 0b 00 xx yy zz <br>
     * if xx is 01, then the block at the minX side of the bb has collision <br>
     * if xx is 11, then the block at the maxX side of the bb has collision <br>
     * if xx is 00, then xx is not used <br>
     * if yy is 01, then the block at the minY side of the bb has collision <br>
     * if yy is 11, then the block at the maxY side of the bb has collision <br>
     * if yy is 00, then yy is not used <br>
     * if zz is 01, then the block at the minZ side of the bb has collision <br>
     * if zz is 11, then the block at the maxZ side of the bb has collision <br>
     * if zz is 00, then zz is not used <br>
     */
    public static byte hasCollisionTickCachedBlocksWithInfo(Level level, @NotNull AxisAlignedBB bb) {
        int[] bounds = getBlockBounds(bb, true);
        int minX = bounds[0];
        int minY = bounds[1];
        int minZ = bounds[2];
        int maxX = bounds[3];
        int maxY = bounds[4];
        int maxZ = bounds[5];
        float centerX = (float) (maxX + minX) / 2;
        float centerY = (float) (maxY + minY) / 2;
        float centerZ = (float) (maxZ + minZ) / 2;
        byte[] result = new byte[]{0};
        boolean found = anyBlockPos(bb, true, (x, y, z) -> {
            Block block = level.getTickCachedBlock(x, y, z, false);
            if (block != null && block.collidesWithBB(bb) && !block.canPassThrough()) {
                byte returnValue = 0;
                if (x < centerX) {
                    returnValue |= 0b010000;
                } else if (x > centerX) {
                    returnValue |= 0b110000;
                }
                if (y < centerY) {
                    returnValue |= 0b0100;
                } else if (y > centerY) {
                    returnValue |= 0b1100;
                }
                if (z < centerZ) {
                    returnValue |= 0b01;
                } else if (z > centerZ) {
                    returnValue |= 0b11;
                }
                result[0] = returnValue;
                return true;
            }
            return false;
        });
        return found ? result[0] : 0;
    }

    public static byte[] appendBytes(byte[] bytes1, byte[]... bytes2) {
        int length = bytes1.length;
        for (byte[] bytes : bytes2) {
            length += bytes.length;
        }

        byte[] appendedBytes = new byte[length];
        System.arraycopy(bytes1, 0, appendedBytes, 0, bytes1.length);
        int index = bytes1.length;

        for (byte[] b : bytes2) {
            System.arraycopy(b, 0, appendedBytes, index, b.length);
            index += b.length;
        }
        return appendedBytes;
    }

    public static byte computeRequiredBits(int min, int max) {
        int value = max - min;
        if (value <= 1) return 1;
        byte bits = 1;
        while (value >= (1 << bits)) {
            bits++;
        }
        return bits;
    }

    public static byte[] convertByteBuf2Array(ByteBuf buf) {
        byte[] payload = new byte[buf.readableBytes()];
        buf.readBytes(payload);
        return payload;
    }

    public static String mapDeviceOSToString(int os) {
        return switch (os) {
            case 1 -> "Android";
            case 2 -> "iOS";
            case 3 -> "macOS";
            case 4 -> "Fire OS";
            case 5 -> "Gear VR";
            case 6 -> "HoloLens";
            case 7, 8 -> "Windows";
            case 9 -> "Dedicated";
            case 10 -> "tvOS";
            case 11 -> "PlayStation";
            case 12 -> "Switch";
            case 13 -> "Xbox";
            case 14 -> "Windows Phone";
            default -> "Unknown";
        };
    }

    /**
     * Asks {@code api.ipify.org} for the public IP address of this machine.
     * <p>
     * This is a blocking network request: the connection attempt and the wait for the response are each
     * limited to 3 seconds. Do not call it from a tick or network thread.
     *
     * @return the address as text, or {@code "unknown"} if the request fails, times out, answers with a status
     * other than 200 or returns an empty body; never null, and no exception is thrown
     */
    public static String getExternalIP() {
        // HttpClient is AutoCloseable since Java 21: closing it stops its selector thread right away
        try (HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .build()) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(new URI("https://api.ipify.org"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return "unknown";
            }
            String ip = response.body().trim();
            return ip.isEmpty() ? "unknown" : ip;
        } catch (Exception e) {
            return "unknown";
        }
    }
}
