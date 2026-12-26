import com.praise.smartvideo.Estimator;
public class TestMain {
    static int pass = 0, fail = 0;
    static void check(String name, boolean ok) { if (ok) pass++; else { fail++; System.out.println("FAIL " + name); } }
    public static void main(String[] a) {
        int br720 = Estimator.smartBitrate(1280, 720, 30, 1.0);
        check("720p smart bitrate sane", br720 > 800_000 && br720 < 3_000_000);
        check("high > balanced > smaller", Estimator.smartBitrate(1280,720,30,1.5) > Estimator.smartBitrate(1280,720,30,0.8)
                && Estimator.smartBitrate(1280,720,30,0.8) > Estimator.smartBitrate(1280,720,30,0.5));
        check("1080 > 720", Estimator.smartBitrate(1920,1080,30,1.0) > br720);
        long est = Estimator.estimateBytes(1_500_000, 128_000, 600);
        check("10min estimate ~122MB", est > 110_000_000 && est < 135_000_000);
        int target = Estimator.bitrateForTarget(25L*1024*1024, 128_000, 600);
        long back = Estimator.estimateBytes(target, 128_000, 600);
        check("target roundtrip", Math.abs(back - 25L*1024*1024) < 1024*1024);
        check("impossible target rejected", Estimator.bitrateForTarget(1024*1024, 128_000, 3600) == -1);
        check("saved percent", Math.abs(Estimator.savedPercent(100, 40) - 60) < 0.01);
        check("human size MB", Estimator.humanSize(25L*1024*1024).contains("MB"));
        check("human time", Estimator.humanTime(754_000).equals("12:34"));
        int[] s = Estimator.scaledSize(1080, 2400, 720);
        check("portrait scale even", s[1] == 720 && s[0] % 2 == 0 && s[0] >= 160);
        int[] keep = Estimator.scaledSize(1280, 720, 4000);
        check("no upscale", keep[0] == 1280 && keep[1] == 720);
        System.out.println(pass + " passed, " + fail + " failed");
        if (fail > 0) System.exit(1);
    }
}
