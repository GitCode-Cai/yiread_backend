package com.yiread.biz.annotation.biz;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.yiread.biz.annotation.domain.AnnotationDO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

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

        List<BoundingBox> boxes = new ArrayList<>();
        JSONArray rects = firstArray(data, "rects");
        if (rects != null) {
            for (Object item : rects) {
                if (item instanceof JSONObject rect) {
                    BoundingBox box = this.rectBox(pageIndex, rect);
                    if (box != null) {
                        boxes.add(box);
                    }
                }
            }
        }

        BoundingBox directRect = this.rectBox(pageIndex, data);
        if (directRect != null) {
            boxes.add(directRect);
        }

        BoundingBox directBox = this.directBox(pageIndex, data);
        if (directBox != null) {
            boxes.add(directBox);
        }

        BoundingBox quadBox = this.quadBox(pageIndex, data);
        if (quadBox != null) {
            boxes.add(quadBox);
        }

        return this.merge(boxes);
    }

    private BoundingBox resolveLine(Integer pageIndex, JSONObject data) {
        if (data == null) {
            return null;
        }
        return this.lineBox(pageIndex, data);
    }

    private BoundingBox resolveRectangle(Integer pageIndex, JSONObject data) {
        if (data == null) {
            return null;
        }
        BoundingBox rect = this.rectBox(pageIndex, data);
        if (rect != null) {
            return rect;
        }
        return this.directBox(pageIndex, data);
    }

    private BoundingBox merge(List<BoundingBox> boxes) {
        if (boxes.isEmpty()) {
            return null;
        }
        double x1 = Double.MAX_VALUE;
        double y1 = Double.MAX_VALUE;
        double x2 = Double.MIN_VALUE;
        double y2 = Double.MIN_VALUE;
        Integer pageIndex = boxes.getFirst().pageIndex();
        for (BoundingBox box : boxes) {
            x1 = Math.min(x1, box.x1());
            y1 = Math.min(y1, box.y1());
            x2 = Math.max(x2, box.x2());
            y2 = Math.max(y2, box.y2());
        }
        return new BoundingBox(pageIndex, x1, y1, x2, y2);
    }

    private BoundingBox directBox(Integer pageIndex, JSONObject json) {
        Double x1 = firstNumber(json, "x1", "left", "minX");
        Double y1 = firstNumber(json, "y1", "top", "minY");
        Double x2 = firstNumber(json, "x2", "right", "maxX");
        Double y2 = firstNumber(json, "y2", "bottom", "maxY");
        if (x1 != null && y1 != null && x2 != null && y2 != null) {
            return normalized(pageIndex, x1, y1, x2, y2);
        }
        return null;
    }

    private BoundingBox rectBox(Integer pageIndex, JSONObject json) {
        Double x = firstNumber(json, "x", "left");
        Double y = firstNumber(json, "y", "top");
        Double width = firstNumber(json, "width", "w");
        Double height = firstNumber(json, "height", "h");
        if (x != null && y != null && width != null && height != null && width >= 0 && height >= 0) {
            return normalized(pageIndex, x, y, x + width, y + height);
        }
        return null;
    }

    private BoundingBox lineBox(Integer pageIndex, JSONObject json) {
        Double x1 = firstNumber(json, "startX", "fromX");
        Double y1 = firstNumber(json, "startY", "fromY");
        Double x2 = firstNumber(json, "endX", "toX");
        Double y2 = firstNumber(json, "endY", "toY");
        if (x1 != null && y1 != null && x2 != null && y2 != null) {
            return normalized(pageIndex, x1, y1, x2, y2);
        }
        return null;
    }

    private BoundingBox quadBox(Integer pageIndex, JSONObject json) {
        JSONArray quadPoints = firstArray(json, "quadPoints", "quads", "points");
        if (quadPoints == null || quadPoints.size() < 4) {
            return null;
        }
        List<Double> numbers = new ArrayList<>();
        for (Object item : quadPoints) {
            if (item instanceof Number number) {
                numbers.add(number.doubleValue());
            }
        }
        if (numbers.size() < 4 || numbers.size() % 2 != 0) {
            return null;
        }

        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = Double.MIN_VALUE;
        double maxY = Double.MIN_VALUE;
        for (int i = 0; i < numbers.size(); i += 2) {
            minX = Math.min(minX, numbers.get(i));
            minY = Math.min(minY, numbers.get(i + 1));
            maxX = Math.max(maxX, numbers.get(i));
            maxY = Math.max(maxY, numbers.get(i + 1));
        }
        return normalized(pageIndex, minX, minY, maxX, maxY);
    }

    private static Double firstNumber(JSONObject json, String... keys) {
        for (String key : keys) {
            Object value = json.get(key);
            if (value instanceof Number number) {
                return number.doubleValue();
            }
        }
        return null;
    }

    private static JSONArray firstArray(JSONObject json, String... keys) {
        for (String key : keys) {
            Object value = json.get(key);
            if (value instanceof JSONArray array) {
                return array;
            }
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
