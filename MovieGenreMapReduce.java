import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

public class MovieGenreMapReduce {
    public static List<AbstractMap.SimpleEntry<String, Double>> map(String filePath) {
        List<AbstractMap.SimpleEntry<String, Double>> mapped = new ArrayList<>();
        try (BufferedReader br = Files.newBufferedReader(Paths.get(filePath), StandardCharsets.UTF_8)) {
            String line;
            boolean headerSkipped = false;
            while ((line = br.readLine()) != null) {
                if (!headerSkipped) { headerSkipped = true; continue; }
                String[] parts = line.split(",");
                if (parts.length < 3) continue;
                String genre = parts[1].trim();
                String profitStr = parts[2].trim();
                if (genre.isEmpty()) continue;
                try {
                    double profit = Double.parseDouble(profitStr);
                    mapped.add(new AbstractMap.SimpleEntry<>(genre, profit));
                } catch (NumberFormatException nfe) { /* skip bad row */ }
            }
        } catch (IOException e) {
            System.err.println("Error reading file: " + e.getMessage());
        }
        return mapped;
    }
    public static Map<String, List<Double>> shuffleAndSort(List<AbstractMap.SimpleEntry<String, Double>> mapped) {
        Map<String, List<Double>> grouped = new TreeMap<>();
        for (AbstractMap.SimpleEntry<String, Double> kv : mapped) {
            grouped.computeIfAbsent(kv.getKey(), k -> new ArrayList<>()).add(kv.getValue());
        }
        return grouped;
    }
    public static Map<String, Double> reduce(Map<String, List<Double>> grouped) {
        Map<String, Double> reduced = new LinkedHashMap<>();
        for (Map.Entry<String, List<Double>> e : grouped.entrySet()) {
            double total = 0.0;
            for (double v : e.getValue()) total += v;
            reduced.put(e.getKey(), total);
        }
        return reduced;
    }
    public static AbstractMap.SimpleEntry<String, Double> findTopGenre(Map<String, Double> reduced) {
        AbstractMap.SimpleEntry<String, Double> top = null;
        for (Map.Entry<String, Double> e : reduced.entrySet()) {
            if (top == null || e.getValue() > top.getValue()) {
                top = new AbstractMap.SimpleEntry<>(e.getKey(), e.getValue());
            }
        }
        return top;
    }
    public static void saveAsCSV(Map<String, Double> reduced, String outCsvPath) {
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(outCsvPath), StandardCharsets.UTF_8))) {
            pw.println("Genre,Total_Profit");
            for (Map.Entry<String, Double> e : reduced.entrySet()) {
                pw.println(e.getKey() + "," + String.format(java.util.Locale.US, "%.2f", e.getValue()));
            }
        } catch (IOException e) {
            System.err.println("Error writing CSV: " + e.getMessage());
        }
    }
    public static void saveAsPKL(Map<String, Double> reduced, AbstractMap.SimpleEntry<String, Double> top, String outPklPath) {
        try (PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(outPklPath), StandardCharsets.UTF_8))) {
            pw.println("{");
            int i = 0, n = reduced.size();
            for (Map.Entry<String, Double> e : reduced.entrySet()) {
                String line = String.format("  \"%s\": %.2f%s", e.getKey(), e.getValue(), (i < n-1 ? "," : ""));
                pw.println(line);
                i++;
            }
            if (n > 0) pw.println(",");
            pw.println("  \"Top_Genre\": \"" + (top == null ? "" : top.getKey()) + "\",");
            pw.println("  \"Top_Genre_Total\": " + (top == null ? 0.0 : top.getValue()));
            pw.println("}");
        } catch (IOException e) {
            System.err.println("Error writing PKL: " + e.getMessage());
        }
    }
    public static void main(String[] args) {
        if (args.length < 2) {
            System.out.println("Usage: java MovieGenreMapReduce <input_csv_path> <output_dir>");
            return;
        }
        String input = args[0];
        String outDir = args[1];
        File out = new File(outDir);
        if (!out.exists()) out.mkdirs();
        List<AbstractMap.SimpleEntry<String, Double>> mapped = map(input);
        Map<String, List<Double>> grouped = shuffleAndSort(mapped);
        Map<String, Double> reduced = reduce(grouped);
        AbstractMap.SimpleEntry<String, Double> top = findTopGenre(reduced);
        String csvOut = outDir + File.separator + "aggregated_output.csv";
        String pklOut = outDir + File.separator + "aggregated_output.pkl";
        saveAsCSV(reduced, csvOut);
        saveAsPKL(reduced, top, pklOut);
        System.out.println("Top Genre: " + (top == null ? "N/A" : top.getKey()) + " => " + (top == null ? 0.0 : top.getValue()));
        System.out.println("Wrote: " + csvOut);
        System.out.println("Wrote: " + pklOut);
    }
}
