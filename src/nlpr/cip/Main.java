package nlpr.cip;

import java.io.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.*;
import java.util.logging.*;
import java.util.function.*;
import java.util.*;

public class Main {

    public static String GetTitleOfPDF(final String pdfFileName) {
        final File pdfFile = new File(pdfFileName);
        try (final PDDocument document = Loader.loadPDF(pdfFile)) {
            final TextLocationExtender stripper = new TextLocationExtender();
            stripper.setSortByPosition(true);
            stripper.setStartPage(0);
            stripper.setEndPage(1);
            stripper.getText(document);
            //System.out.println(stripper.getTitle());
            return clean_file_name(stripper.getTitle());
        }
        catch (Exception e) {
            System.err.println("this file is wrong!!!\t" + pdfFileName);
            return null;
        }
    }

    public static void changeName(final String input_file_name) {
        if (!input_file_name.toLowerCase().endsWith(".pdf")) {
            return;
        }
        final String output_File_name = GetTitleOfPDF(input_file_name);
        if (output_File_name != null && output_File_name.replaceAll(" ", "").length() > 0 && output_File_name.length() < 250) {
            final String new_file_name = output_File_name + ".pdf";
            if (new_file_name.equalsIgnoreCase(new File(input_file_name).getName())) {
                return;
            }
            change_one_file_name(input_file_name, new_file_name);
        }
    }

    /**
     * 把 original 重命名为 target（target 必须是含扩展名的完整文件名）。
     * 若目标名已占用，则在扩展名前追加 _1.._10 重试；若重试名就是文件自身，视为已就位。
     * @return 实际落盘的文件名；失败（含重试耗尽或重命名抛错）时返回 null。
     */
    public static String change_one_file_name(final String original, final String target) {
        final File f = new File(original);
        final String c = f.getParent();
        final int dot = target.lastIndexOf('.');
        final String base = dot >= 0 ? target.substring(0, dot) : target;
        final String ext = dot >= 0 ? target.substring(dot) : "";
        File mm = new File(c + File.separator + target);
        try {
            int number = 1;
            while (!isSameFile(f, mm) && !f.renameTo(mm)) {
                mm = new File(c + File.separator + base + "_" + number + ext);
                if (++number > 10) {
                    System.err.println("rename failed (too many conflicts): " + f.getAbsolutePath());
                    return null;
                }
            }
            if (isSameFile(f, mm)) {
                // 目标名（含 _N 回退名）就是文件自身：已处于去重后的名字，无需改名
                return mm.getName();
            }
        } catch (Exception e) {
            System.err.println("rename error: " + f.getAbsolutePath() + "\t" + e);
            return null;
        }
        System.out.println("rename:" + f.getAbsolutePath() + "\tto\t" + mm.getAbsolutePath());
        return mm.getName();
    }

    private static boolean isSameFile(final File a, final File b) {
        try {
            return a.getCanonicalPath().equalsIgnoreCase(b.getCanonicalPath());
        } catch (IOException e) {
            return false;
        }
    }

    public static String clean_file_name(String input) {
        if (input == null) {
            return null;
        }
        input = input.replace("- ", "");
        // 替换 Windows/Linux 下不允许出现在文件名里的字符
        input = input.replaceAll("\\?|\u3001|\u2572|/|\\\\|\\*|<|>|:|\\||\"", "_");
        // 去掉控制字符、压缩多余空白
        input = input.replaceAll("[\\x00-\\x1F]", "").replaceAll("\\s{2,}", " ").trim();
        // Windows 不允许文件名以空格或点结尾
        input = input.replaceAll("[. ]+$", "");
        return input;
    }

    /**
     * 规范化用户输入或命令行传入的路径：去首尾空白、去包裹引号，兼容 file:// URI。
     * Windows 下右键「复制文件地址」得到的是带引号的路径，必须先去引号才能用。
     */
    public static String normalizePath(final String raw) {
        if (raw == null) {
            return "";
        }
        String p = raw.trim();
        if (p.length() >= 2) {
            final char first = p.charAt(0);
            final char last = p.charAt(p.length() - 1);
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                p = p.substring(1, p.length() - 1);
            }
        }
        if (p.regionMatches(true, 0, "file:///", 0, 8)) {
            p = p.substring(8);
        } else if (p.regionMatches(true, 0, "file://", 0, 7)) {
            p = p.substring(7);
        }
        return p.trim();
    }

    public static void main(final String[] args) {
        Logger.getLogger("org.apache.pdfbox").setLevel(Level.OFF);
        if (args.length == 0) {
            System.err.println("Usage: java -jar PdfAutoRenameTools.jar <pdf-file-or-directory> ...");
            System.err.println("Hint: double-click PdfAutoRenameTools_GUI.jar for the window UI.");
            return;
        }
        for (final String arg : args) {
            processPath(Main.normalizePath(arg));
        }
    }

    /** 处理单个路径参数：PDF 文件则直接改名，目录则递归处理其下所有 PDF。 */
    private static void processPath(final String path) {
        if (path.isEmpty()) {
            return;
        }
        final File target = new File(path);
        if (target.isFile()) {
            if (target.getName().toLowerCase().endsWith(".pdf")) {
                Main.changeName(target.getPath());
            } else {
                System.err.println("not a pdf file: " + path);
            }
        } else if (target.isDirectory()) {
            final List<String> files = utils.GetDirFiles(path);
            files.parallelStream().forEach(Main::changeName);
        } else {
            System.err.println("path does not exist: " + path);
        }
    }
}
