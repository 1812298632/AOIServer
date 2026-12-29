package cn.cowin.njgz_aoi.service.Impl.gsnh;

import org.apache.commons.math3.fitting.GaussianCurveFitter;
import org.apache.commons.math3.fitting.WeightedObservedPoints;
import java.util.Arrays;

/**
 * 高斯拟合工具类
 * 输入 x/y 数组 → 输出峰值、峰值x、半高宽、置信度R²
 * 规则：R² < 0.9 → 峰值、峰值x = 0
 */
public class GaussianFitUtil {

    /**
     * 高斯拟合主方法
     * @param x  x坐标数组
     * @param y  y坐标数组
     * @return [峰值, 峰值对应x, 半高宽FWHM, 置信度R²]
     */
    public static double[] fitGaussian(double[] x, double[] y) {
        try {
            // 1. 装载数据
            WeightedObservedPoints points = new WeightedObservedPoints();
            for (int i = 0; i < x.length; i++) {
                points.add(x[i], y[i]);
            }

            // 2. 高斯拟合
            GaussianCurveFitter fitter = GaussianCurveFitter.create();
            double[] param = fitter.fit(points.toList());

            // 拟合参数：param[0]=正态项系数, param[1]=均值(中心x), param[2]=标准差
            double A = param[0];
            double mu = param[1];
            double sigma = param[2];

            // 3. 计算峰值
            double peakValue = A;

            // 4. 峰值对应的 x = 均值 mu
            double peakX = mu;

            // 5. 半高宽 FWHM = 2.3548 * sigma
            double fwhm = 2.3548 * sigma;

            // 6. 计算拟合置信度 R²
            double rSquared = calculateRSquared(x, y, A, mu, sigma);

            // 7. 规则：置信度 < 0.9 → 峰值、峰值x 返回 0
            if (rSquared < 0.9) {
                peakValue = 0;
                peakX = 0;
            }

            return new double[]{peakValue, peakX, fwhm, rSquared};

        } catch (Exception e) {
            // 拟合失败，全部返回0
            return new double[]{0, 0, 0, 0};
        }
    }

    /**
     * 计算拟合优度 R²
     */
    private static double calculateRSquared(double[] x, double[] y, double A, double mu, double sigma) {
        int n = x.length;
        double yMean = Arrays.stream(y).average().getAsDouble();

        double ssTotal = 0;
        double ssResidual = 0;

        for (int i = 0; i < n; i++) {
            double xi = x[i];
            double yi = y[i];
            double yFit = A * Math.exp(-Math.pow(xi - mu, 2) / (2 * sigma * sigma));

            ssTotal += Math.pow(yi - yMean, 2);
            ssResidual += Math.pow(yi - yFit, 2);
        }

        return 1 - (ssResidual / ssTotal);
    }

    // ===================== 测试：直接运行 =====================
    public static void main(String[] args) {
        // 你的原始数据
        double[] x = {
                10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20
        };
        double[] y = {
                4259.8, 4396.8, 4496.5, 4580.8, 4659.0,
                4694.8, 4713.8, 4707.4, 4688.0, 4636.5, 4567.8
        };

        // 执行拟合
        double[] result = fitGaussian(x, y);

        // 输出结果（保留4位小数，和你要求一致）
        double peak = result[0];
        double peakX = result[1];
        double fwhm = result[2];
        double r2 = result[3];

        System.out.printf("峰值：%.2f\n", peak);
        System.out.printf("峰值对应的 x：%.4f\n", peakX);
        System.out.printf("半高宽 FWHM：%.4f\n", fwhm);
        System.out.printf("拟合置信度（R²）：%.4f\n", r2);
    }
}