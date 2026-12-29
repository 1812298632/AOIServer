package cn.cowin.njgz_aoi.utils;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/21 14:19
 */
public class DateParser {
    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    public static Date parseDate(String dateStr) throws ParseException, ParseException {
        return dateFormat.parse(dateStr);
    }
}
