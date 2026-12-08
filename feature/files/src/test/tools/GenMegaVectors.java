// Modified by saki-LinkDeck, 2026-12-08: M3 Mega 测试向量生成器（dev 期工具，Gradle 不编译 src/test/tools）
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Random;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 生成 Mega 自研解密（MegaCrypto）的固定测试向量。
 *
 * 固定随机种子，输出稳定；只用 JDK 自带 javax.crypto，不依赖任何外部资源。
 * 这里的加密实现与被测 Kotlin 实现相互独立，用来交叉验证。
 *
 * 用法：javac -d /tmp/gen GenMegaVectors.java && java -cp /tmp/gen GenMegaVectors <输出目录>
 */
public final class GenMegaVectors {
    private static final long SEED = 20261208L;
    private static final String SCHEMA = "saki-linkdeck/m3-fixture/1";
    private static final String ROOT = "ROOT0001A";
    private static final String DIR = "DIR00001B";
    private static final String FILE1 = "FILE0001C";
    private static final String FILE2 = "FILE0002D";
    private static final String DECOY = "DECOY0001E";

    private GenMegaVectors() {
    }

    public static void main(String[] args) throws Exception {
        File out = new File(args.length > 0 ? args[0] : "feature/files/src/test/resources/fixtures/mega");
        if (!out.isDirectory() && !out.mkdirs()) {
            throw new IllegalStateException("cannot mkdir " + out);
        }
        write(new File(out, "crypto-vector.json"), cryptoVector());
        write(new File(out, "folder-nodes.json"), folderNodes());
        System.out.println("fixtures written to " + out.getAbsolutePath());
    }

    // ---------------------------------------------------------------- 工具

    private static void write(File file, String text) throws Exception {
        try (Writer w = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            w.write(text);
        }
    }

    private static byte[] rand(Random r, int n) {
        byte[] b = new byte[n];
        r.nextBytes(b);
        return b;
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) {
            sb.append(String.format("%02x", x));
        }
        return sb.toString();
    }

    private static String sha256Hex(byte[] b) throws Exception {
        return hex(MessageDigest.getInstance("SHA-256").digest(b));
    }

    private static Cipher ecb(int mode, byte[] key) throws Exception {
        Cipher c = Cipher.getInstance("AES/ECB/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"));
        return c;
    }

    /** AES-CTR：计数器块 = nonce(8) ‖ 大端 8 字节块序号（块序号 = 偏移 >>> 4）。 */
    private static byte[] ctr(byte[] key, byte[] nonce, byte[] data, long startOffset) throws Exception {
        Cipher c = ecb(Cipher.ENCRYPT_MODE, key);
        byte[] out = new byte[data.length];
        int i = 0;
        while (i < data.length) {
            long abs = startOffset + i;
            long blockIndex = abs >>> 4;
            byte[] counter = new byte[16];
            System.arraycopy(nonce, 0, counter, 0, 8);
            for (int j = 0; j < 8; j++) {
                counter[8 + j] = (byte) (blockIndex >>> (56 - 8 * j));
            }
            byte[] ks = c.doFinal(counter);
            int inBlock = (int) (abs & 15L);
            int n = Math.min(16 - inBlock, data.length - i);
            for (int k = 0; k < n; k++) {
                out[i + k] = (byte) (data[i + k] ^ ks[inBlock + k]);
            }
            i += n;
        }
        return out;
    }

    /** 零 IV 的 AES-CBC-MAC，前后 8 字节异或折叠；空数据返回 8 个零字节。 */
    private static byte[] metaMac(byte[] key, byte[] data) throws Exception {
        if (data.length == 0) {
            return new byte[8];
        }
        Cipher c = ecb(Cipher.ENCRYPT_MODE, key);
        byte[] acc = new byte[16];
        int off = 0;
        while (off < data.length) {
            byte[] block = new byte[16];
            int n = Math.min(16, data.length - off);
            System.arraycopy(data, off, block, 0, n);
            for (int j = 0; j < 16; j++) {
                acc[j] ^= block[j];
            }
            acc = c.doFinal(acc);
            off += n;
        }
        byte[] mac = new byte[8];
        for (int j = 0; j < 8; j++) {
            mac[j] = (byte) (acc[j] ^ acc[j + 8]);
        }
        return mac;
    }

    /** 属性加密：AES/CBC/NoPadding，零 IV，JSON 用 NUL 补齐到 16 倍数。 */
    private static byte[] attrEncrypt(byte[] key, String json) throws Exception {
        byte[] raw = json.getBytes(StandardCharsets.UTF_8);
        int padded = ((raw.length + 15) / 16) * 16;
        byte[] in = new byte[padded];
        System.arraycopy(raw, 0, in, 0, raw.length);
        Cipher c = Cipher.getInstance("AES/CBC/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(new byte[16]));
        return c.doFinal(in);
    }

    /** 节点密钥包裹：AES/ECB/NoPadding。 */
    private static byte[] wrap(byte[] parentKey, byte[] nodeKey) throws Exception {
        return ecb(Cipher.ENCRYPT_MODE, parentKey).doFinal(nodeKey);
    }

    private static String q(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '"' || ch == '\\') {
                sb.append('\\').append(ch);
            } else if (ch < 0x20) {
                sb.append(String.format("\\u%04x", (int) ch));
            } else {
                sb.append(ch);
            }
        }
        return sb.append('"').toString();
    }

    private static String qn(String s) {
        return s == null ? "null" : q(s);
    }

    // ---------------------------------------------------------------- crypto-vector.json

    private static String cryptoVector() throws Exception {
        Random r = new Random(SEED);
        int[] sizes = {4099, 17, 4096, 0};
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"schema\": ").append(q(SCHEMA)).append(",\n");
        sb.append("  \"kind\": \"mega-crypto-vector\",\n");
        sb.append("  \"dependsOnExternalResource\": false,\n");
        sb.append("  \"note\": \"由 GenMegaVectors.java 以固定种子自生成；失败即实现错误，不存在链接失效歧义\",\n");
        sb.append("  \"seed\": ").append(SEED).append(",\n");
        sb.append("  \"cases\": [\n");
        for (int i = 0; i < sizes.length; i++) {
            int size = sizes[i];
            byte[] aesKey = rand(r, 16);
            byte[] nonce = rand(r, 8);
            byte[] plain = rand(r, size);
            byte[] cipherText = ctr(aesKey, nonce, plain, 0L);
            byte[] mac = metaMac(aesKey, cipherText);
            byte[] linkKey = new byte[32];
            System.arraycopy(aesKey, 0, linkKey, 0, 16);
            System.arraycopy(nonce, 0, linkKey, 16, 8);
            System.arraycopy(mac, 0, linkKey, 24, 8);
            String attrJson = "{\"n\":\"case-" + size + ".bin\"}";
            byte[] attrs = attrEncrypt(aesKey, attrJson);
            sb.append("    {\n");
            sb.append("      \"name\": ").append(q("plain-" + size)).append(",\n");
            sb.append("      \"plaintextLength\": ").append(size).append(",\n");
            sb.append("      \"linkKeyBase64\": ").append(q(b64(linkKey))).append(",\n");
            sb.append("      \"aesKeyBase64\": ").append(q(b64(aesKey))).append(",\n");
            sb.append("      \"nonceBase64\": ").append(q(b64(nonce))).append(",\n");
            sb.append("      \"metaMacBase64\": ").append(q(b64(mac))).append(",\n");
            sb.append("      \"plaintextBase64\": ").append(q(b64(plain))).append(",\n");
            sb.append("      \"ciphertextBase64\": ").append(q(b64(cipherText))).append(",\n");
            sb.append("      \"plaintextSha256\": ").append(q(sha256Hex(plain))).append(",\n");
            sb.append("      \"attrJson\": ").append(q(attrJson)).append(",\n");
            sb.append("      \"attrsBase64\": ").append(q(b64(attrs))).append("\n");
            sb.append(i == sizes.length - 1 ? "    }\n" : "    },\n");
        }
        sb.append("  ],\n");
        sb.append("  \"nodeKeyWrap\": [\n");
        byte[] parentA = rand(r, 16);
        byte[] node16 = rand(r, 16);
        byte[] parentB = rand(r, 16);
        byte[] node32 = rand(r, 32);
        byte[][] parents = {parentA, parentB};
        byte[][] nodes = {node16, node32};
        String[] wrapNames = {"wrap-16", "wrap-32"};
        for (int i = 0; i < 2; i++) {
            sb.append("    {\n");
            sb.append("      \"name\": ").append(q(wrapNames[i])).append(",\n");
            sb.append("      \"parentKeyBase64\": ").append(q(b64(parents[i]))).append(",\n");
            sb.append("      \"nodeKeyBase64\": ").append(q(b64(nodes[i]))).append(",\n");
            sb.append("      \"wrappedKeyHandle\": ").append(q(ROOT)).append(",\n");
            sb.append("      \"wrappedKeyBase64\": ").append(q(b64(wrap(parents[i], nodes[i])))).append("\n");
            sb.append(i == 1 ? "    }\n" : "    },\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    // ---------------------------------------------------------------- folder-nodes.json

    private static String folderNodes() throws Exception {
        Random r = new Random(SEED + 1L);
        byte[] shareKey = rand(r, 16);
        byte[] dirKey = rand(r, 16);
        byte[] file1Key = rand(r, 32);
        byte[] file2Key = rand(r, 32);
        byte[] wrongKey = rand(r, 16);
        byte[] decoyNodeKey = rand(r, 16);
        byte[] decoyAttrKey = rand(r, 16);

        String rootAttrs = b64(attrEncrypt(shareKey, "{\"n\":\"根目录\"}"));
        String dirAttrs = b64(attrEncrypt(dirKey, "{\"n\":\"子目录\"}"));
        String file1Attrs = b64(attrEncrypt(java.util.Arrays.copyOfRange(file1Key, 0, 16), "{\"n\":\"notes.txt\"}"));
        String file2Attrs = b64(attrEncrypt(java.util.Arrays.copyOfRange(file2Key, 0, 16), "{\"n\":\"报告.pdf\"}"));
        String decoyAttrs = b64(attrEncrypt(decoyAttrKey, "{\"n\":\"decoy.bin\"}"));

        String dirK = ROOT + ":" + b64(wrap(shareKey, dirKey));
        String file1K = ROOT + ":" + b64(wrap(shareKey, file1Key));
        String file2K = DIR + ":" + b64(wrap(dirKey, file2Key));
        String decoyK = ROOT + ":" + b64(wrap(wrongKey, decoyNodeKey));

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"schema\": ").append(q(SCHEMA)).append(",\n");
        sb.append("  \"kind\": \"mega-folder-nodes\",\n");
        sb.append("  \"dependsOnExternalResource\": false,\n");
        sb.append("  \"note\": \"匿名文件夹节点树；FILE0002D 由目录密钥包裹以覆盖第二轮解包，DECOY0001E 为错误密钥包裹的诱饵\",\n");
        sb.append("  \"seed\": ").append(SEED + 1L).append(",\n");
        sb.append("  \"rootHandle\": ").append(q(ROOT)).append(",\n");
        sb.append("  \"shareKeyBase64\": ").append(q(b64(shareKey))).append(",\n");
        sb.append("  \"nodes\": [\n");
        sb.append("    {\"h\": ").append(q(ROOT)).append(", \"t\": 1, \"a\": ").append(q(rootAttrs))
          .append(", \"s\": 0, \"ts\": 1700000000},\n");
        sb.append("    {\"h\": ").append(q(DIR)).append(", \"p\": ").append(q(ROOT)).append(", \"t\": 1, \"a\": ")
          .append(q(dirAttrs)).append(", \"k\": ").append(q(dirK)).append(", \"s\": 0, \"ts\": 1700000100},\n");
        sb.append("    {\"h\": ").append(q(FILE1)).append(", \"p\": ").append(q(ROOT)).append(", \"t\": 0, \"a\": ")
          .append(q(file1Attrs)).append(", \"k\": ").append(q(file1K)).append(", \"s\": 4099, \"ts\": 1700000200},\n");
        sb.append("    {\"h\": ").append(q(FILE2)).append(", \"p\": ").append(q(DIR)).append(", \"t\": 0, \"a\": ")
          .append(q(file2Attrs)).append(", \"k\": ").append(q(file2K)).append(", \"s\": 17, \"ts\": 1700000300},\n");
        sb.append("    {\"h\": ").append(q(DECOY)).append(", \"p\": ").append(q(ROOT)).append(", \"t\": 0, \"a\": ")
          .append(q(decoyAttrs)).append(", \"k\": ").append(q(decoyK)).append(", \"s\": 1, \"ts\": 1700000400}\n");
        sb.append("  ],\n");
        sb.append("  \"expect\": [\n");
        sb.append("    {\"handle\": ").append(q(ROOT)).append(", \"parentHandle\": null, \"type\": 1, \"name\": ")
          .append(q("根目录")).append(", \"size\": 0, \"mtime\": 1700000000, \"keyBase64\": ")
          .append(q(b64(shareKey))).append("},\n");
        sb.append("    {\"handle\": ").append(q(DIR)).append(", \"parentHandle\": ").append(q(ROOT))
          .append(", \"type\": 1, \"name\": ").append(q("子目录")).append(", \"size\": 0, \"mtime\": 1700000100, \"keyBase64\": ")
          .append(q(b64(dirKey))).append("},\n");
        sb.append("    {\"handle\": ").append(q(FILE1)).append(", \"parentHandle\": ").append(q(ROOT))
          .append(", \"type\": 0, \"name\": ").append(q("notes.txt")).append(", \"size\": 4099, \"mtime\": 1700000200, \"keyBase64\": ")
          .append(q(b64(file1Key))).append("},\n");
        sb.append("    {\"handle\": ").append(q(FILE2)).append(", \"parentHandle\": ").append(q(DIR))
          .append(", \"type\": 0, \"name\": ").append(q("报告.pdf")).append(", \"size\": 17, \"mtime\": 1700000300, \"keyBase64\": ")
          .append(q(b64(file2Key))).append("},\n");
        sb.append("    {\"handle\": ").append(q(DECOY)).append(", \"parentHandle\": ").append(q(ROOT))
          .append(", \"type\": 0, \"name\": null, \"size\": 1, \"mtime\": 1700000400, \"keyBase64\": null}\n");
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }
}
