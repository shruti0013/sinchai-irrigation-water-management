package com.gis.db;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Reference reservoir values supplied for the development/demo simulation.
 *
 * These values are sample points. The simulator interpolates between them.
 */
public final class DamReferenceData {

    /*
     * Supervisor specified:
     *
     * Live Storage % = Live Storage / 740.168 * 100
     */
    public static final BigDecimal LIVE_CAPACITY =
            new BigDecimal("740.168");


    public static final class Point {

        public final double level;
        public final double live;
        public final double gross;
        public final double previousYearLive;


        public Point(
                double level,
                double live,
                double gross,
                double previousYearLive) {

            this.level = level;
            this.live = live;
            this.gross = gross;
            this.previousYearLive = previousYearLive;
        }
    }


    /*
     * Reference values supplied by the supervisor.
     *
     * Previous-year values are taken from the sample data as well.
     */
    private static final List<Point> POINTS =
            Collections.unmodifiableList(Arrays.asList(

                    new Point(
                            242.53,
                            218.201,
                            624.108,
                            197.088
                    ),

                    new Point(
                            242.80,
                            255.056,
                            660.963,
                            91.899
                    ),

                    new Point(
                            242.81,
                            256.191,
                            662.098,
                            115.626
                    ),

                    new Point(
                            242.87,
                            265.310,
                            671.217,
                            191.916
                    ),

                    new Point(
                            243.54,
                            366.928,
                            772.835,
                            275.389
                    ),

                    new Point(
                            244.00,
                            443.289,
                            849.196,
                            230.369
                    )
            ));


    private DamReferenceData() {
    }


    public static List<Point> points() {
        return POINTS;
    }


    public static double minLevel() {
        return POINTS.get(0).level;
    }


    public static double maxLevel() {
        return POINTS.get(POINTS.size() - 1).level;
    }


    /**
     * Find the two reference levels around the requested level
     * and calculate the corresponding storage values using
     * simple linear interpolation.
     */
    public static Point interpolate(double level) {

        /*
         * Keep the level inside the reference range.
         */
        if (level <= minLevel()) {
            return POINTS.get(0);
        }


        if (level >= maxLevel()) {
            return POINTS.get(POINTS.size() - 1);
        }


        /*
         * Find the lower and upper reference points.
         */
        for (int i = 0; i < POINTS.size() - 1; i++) {

            Point lower = POINTS.get(i);
            Point upper = POINTS.get(i + 1);


            if (level >= lower.level &&
                level <= upper.level) {

                /*
                 * Linear interpolation ratio.
                 */
                double ratio =
                        (level - lower.level)
                        / (upper.level - lower.level);


                double live =
                        interpolate(
                                lower.live,
                                upper.live,
                                ratio
                        );


                double gross =
                        interpolate(
                                lower.gross,
                                upper.gross,
                                ratio
                        );


                double previousYearLive =
                        interpolate(
                                lower.previousYearLive,
                                upper.previousYearLive,
                                ratio
                        );


                return new Point(
                        level,
                        live,
                        gross,
                        previousYearLive
                );
            }
        }


        return POINTS.get(POINTS.size() - 1);
    }


    private static double interpolate(
            double lower,
            double upper,
            double ratio) {

        return lower + (upper - lower) * ratio;
    }
}