package com.yiread.biz.annotation.biz;

import com.alibaba.fastjson.JSONObject;
import com.yiread.biz.annotation.domain.AnnotationDO;
import org.springframework.stereotype.Component;

@Component
public class AnnotationGeometryResolver {
    public BoundingBox resolve(AnnotationDO annotation) {
        if (annotation == null || annotation.getType() == null || annotation.getPageIndex() == null) {
            return null;
        }

        return switch (annotation.getType()) {
            case HIGHLIGHT -> this.resolveTextMark(annotation.getPageIndex(), annotation.getHighlightData());
            case UNDERLINE -> this.resolveTextMark(annotation.getPageIndex(), annotation.getUnderlineData());
            case LINE -> this.resolveLine(annotation.getPageIndex(), annotation.getLineData());
            case RECTANGLE -> this.resolveRectangle(annotation.getPageIndex(), annotation.getRectangleData());
        };
    }

    private BoundingBox resolveTextMark(Integer pageIndex, JSONObject data) {
        if (data == null) {
            return null;
        }
        return this.nestedRectBox(pageIndex, data.getJSONObject("rect"));
    }

    private BoundingBox resolveLine(Integer pageIndex, JSONObject data) {
        if (data == null) {
            return null;
        }
        BoundingBox rect = this.nestedRectBox(pageIndex, data.getJSONObject("rect"));
        if (rect != null) {
            return rect;
        }
        return this.linePointsBox(pageIndex, data.getJSONObject("linePoints"));
    }

    private BoundingBox resolveRectangle(Integer pageIndex, JSONObject data) {
        if (data == null) {
            return null;
        }
        return this.nestedRectBox(pageIndex, data.getJSONObject("rect"));
    }

    private BoundingBox nestedRectBox(Integer pageIndex, JSONObject rect) {
        if (rect == null) {
            return null;
        }
        JSONObject origin = rect.getJSONObject("origin");
        JSONObject size = rect.getJSONObject("size");
        if (origin == null || size == null) {
            return null;
        }
        Double x = numberAt(origin, "x");
        Double y = numberAt(origin, "y");
        Double width = numberAt(size, "width");
        Double height = numberAt(size, "height");
        if (x == null || y == null || width == null || height == null || width < 0 || height < 0) {
            return null;
        }
        return normalized(pageIndex, x, y, x + width, y + height);
    }

    private BoundingBox linePointsBox(Integer pageIndex, JSONObject linePoints) {
        if (linePoints == null) {
            return null;
        }
        JSONObject start = linePoints.getJSONObject("start");
        JSONObject end = linePoints.getJSONObject("end");
        if (start == null || end == null) {
            return null;
        }
        Double x1 = numberAt(start, "x");
        Double y1 = numberAt(start, "y");
        Double x2 = numberAt(end, "x");
        Double y2 = numberAt(end, "y");
        if (x1 == null || y1 == null || x2 == null || y2 == null) {
            return null;
        }
        return normalized(pageIndex, x1, y1, x2, y2);
    }

    private static Double numberAt(JSONObject json, String key) {
        Object value = json.get(key);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        return null;
    }

    private BoundingBox normalized(Integer pageIndex, double x1, double y1, double x2, double y2) {
        return new BoundingBox(pageIndex, Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2));
    }

    public record BoundingBox(Integer pageIndex, double x1, double y1, double x2, double y2) {
        public double overlapArea(BoundingBox other) {
            double left = Math.max(this.x1, other.x1);
            double top = Math.max(this.y1, other.y1);
            double right = Math.min(this.x2, other.x2);
            double bottom = Math.min(this.y2, other.y2);
            if (right <= left || bottom <= top) {
                return 0d;
            }
            return (right - left) * (bottom - top);
        }
    }
}
