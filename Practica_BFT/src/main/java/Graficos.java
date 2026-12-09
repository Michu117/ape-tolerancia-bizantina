import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.io.IOException;
import java.util.List;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.CategoryLabelPositions;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.labels.StandardCategoryItemLabelGenerator;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.data.category.DefaultCategoryDataset;

// Genera los gráficos de la Parte 4 con JFreeChart (PNG de 800x500)
public class Graficos {

    static final int ANCHO = 800;
    static final int ALTO = 500;
    static final Color AZUL = new Color(0x2E, 0x6F, 0xB5);
    static final Color NARANJA = new Color(0xE0, 0x7B, 0x28);

    // Datos de un escenario de la Parte 4
    public record Escenario(int n, int bizantinos, int rondas, int consensoHonesto,
                            int sinConsenso, int conInconsistencias) {
        boolean cumple() {
            return n >= 3 * bizantinos + 1;
        }
    }

    public static void generar(List<Escenario> escenarios, File carpeta) throws IOException {
        carpeta.mkdirs();

        // 1. % de rondas con consenso honesto según el número de bizantinos (series N=5 y N=7)
        DefaultCategoryDataset consenso = new DefaultCategoryDataset();
        for (Escenario e : escenarios) {
            double porcentaje = 100.0 * e.consensoHonesto() / e.rondas();
            consenso.addValue(porcentaje, "N = " + e.n(), String.valueOf(e.bizantinos()));
        }
        JFreeChart g1 = ChartFactory.createBarChart(
                "Consenso honesto según el número de nodos bizantinos",
                "Nodos bizantinos", "Rondas con consenso honesto (%)",
                consenso, PlotOrientation.VERTICAL, true, false, false);
        estilo(g1, "%");
        ((NumberAxis) g1.getCategoryPlot().getRangeAxis()).setRange(0, 110);
        ChartUtils.saveChartAsPNG(new File(carpeta, "consenso_por_bizantinos.png"), g1, ANCHO, ALTO);

        // 2. Rondas sin consenso en cada escenario
        DefaultCategoryDataset sinConsenso = new DefaultCategoryDataset();
        for (Escenario e : escenarios) {
            sinConsenso.addValue(e.sinConsenso(), "Rondas sin consenso", "N=" + e.n() + ", " + e.bizantinos() + " biz.");
        }
        JFreeChart g2 = ChartFactory.createBarChart(
                "Rondas sin consenso por escenario (de " + escenarios.get(0).rondas() + ")",
                "Escenario (N nodos, bizantinos)", "Rondas sin consenso",
                sinConsenso, PlotOrientation.VERTICAL, false, false, false);
        // Azul: cumple N >= 3f+1; naranja: no cumple
        g2.getCategoryPlot().setRenderer(new BarRenderer() {
            @Override
            public java.awt.Paint getItemPaint(int fila, int columna) {
                return escenarios.get(columna).cumple() ? AZUL : NARANJA;
            }
        });
        estilo(g2, "");
        g2.addSubtitle(new org.jfree.chart.title.TextTitle(
                "Azul: cumple N ≥ 3f+1    Naranja: no cumple", new Font("DejaVu Sans", Font.PLAIN, 13)));
        NumberAxis eje = (NumberAxis) g2.getCategoryPlot().getRangeAxis();
        eje.setRange(0, escenarios.get(0).rondas());
        eje.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        ChartUtils.saveChartAsPNG(new File(carpeta, "rondas_sin_consenso.png"), g2, ANCHO, ALTO);
    }

    // Fondo blanco, colores fijos y el valor encima de cada barra
    private static void estilo(JFreeChart grafico, String sufijo) {
        grafico.setBackgroundPaint(Color.WHITE);
        grafico.getTitle().setFont(new Font("DejaVu Sans", Font.BOLD, 18));
        CategoryPlot plot = grafico.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        CategoryAxis ejeX = plot.getDomainAxis();
        ejeX.setCategoryLabelPositions(CategoryLabelPositions.STANDARD);

        BarRenderer barras = (BarRenderer) plot.getRenderer();
        barras.setBarPainter(new StandardBarPainter());
        barras.setShadowVisible(false);
        barras.setItemMargin(0.05);
        barras.setSeriesPaint(0, AZUL);
        barras.setSeriesPaint(1, NARANJA);
        barras.setDefaultItemLabelGenerator(new StandardCategoryItemLabelGenerator(
                "{2}" + sufijo, new java.text.DecimalFormat("0")));
        barras.setDefaultItemLabelsVisible(true);
        barras.setDefaultItemLabelFont(new Font("DejaVu Sans", Font.PLAIN, 12));
    }
}
