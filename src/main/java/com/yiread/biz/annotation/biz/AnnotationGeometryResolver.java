package com.yiread.biz.annotation.biz;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.yiread.biz.annotation.domain.AnnotationDO;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

@Component
public class AnnotationGeometryResolver {
    public BoundingBox resolve(AnnotationDO annotation) {
        List<BoundingBox> boxes = new ArrayList<>();
        collect(annotation.getHighlightData(), boxes, 0);
        collect(annotation.getUnderlineData(), boxes, 0);
        collect(annotation.getRectangleData(), boxes, 0);
        collect(annotation.getLineData(), boxes, 0);

        if (boxes.isEmpty()) {
            return null;
        }
        double x1 = Double.MAX_VALUE;
        double y1 = Double.MAX_VALUE;
        double x2 = Double.MIN_VALUE;
        double y2 = Double.MIN_VALUE;
        for (BoundingBox box : boxes) {
            x1 = Math.min(x1, box.x1());
            y1 = Math.min(y1, box.y1());
            x2 = Math.max(x2, box.x2());
            y2 = Math.max(y2, box.y2());
        }
        return new BoundingBox(annotation.getPageIndex(), x1, y1, x2, y2);
    }

    private void collect(Object node, List<BoundingBox> out, int depth) {
        if (node == null || depth > 6) {
            return;
        }
        if (node instanceof JSONObject jsonObject) {
            BoundingBox direct = directBox(jsonObject);
            if (direct != null) {
                out.add(direct);
            }
            BoundingBox line = lineBox(jsonObject);
            if (line != null) {
                out.add(line);
            }
            BoundingBox rect = rectBox(jsonObject);
            if (rect != null) {
                out.add(rect);
            }
            BoundingBox quad = quadBox(jsonObject);
            if (quad != null) {
                out.add(quad);
            }
            for (Map.Entry<String, Object> entry : jsonObject.entrySet()) {
                collect(entry.getValue(), out, depth + 1);
            }
            return;
        }
        if (node instanceof JSONArray array) {
            BoundingBox arrayBox = arrayBox(array);
            if (arrayBox != null) {
                out.add(arrayBox);
            }
            for (Object child : array) {
                collect(child, out, depth + 1);
            }
            return;
        }
        if (node instanceof Collection<?> collection) {
            for (Object child : collection) {
                collect(child, out, depth + 1);
            }
        }
    }

    private BoundingBox directBox(JSONObject json) {
        Double x1 = firstNumber(json, "x1", "left", "minX");
        Double y1 = firstNumber(json, "y1", "top", "minY");
        Double x2 = firstNumber(json, "x2", "right", "maxX");
        Double y2 = firstNumber(json, "y2", "bottom", "maxY");
        if (x1 != null && y1 != null && x2 != null && y2 != null) {
            return normalized(x1, y1, x2, y2);
        }
        return null;
    }

    private BoundingBox rectBox(JSONObject json) {
        Double x = firstNumber(json, "x", "left");
        Double y = firstNumber(json, "y", "top");
        Double width = firstNumber(json, "width", "w");
        Double height = firstNumber(json, "height", "h");
        if (x != null && y != null && width != null && height != null && width >= 0 && height >= 0) {
            return normalized(x, y, x + width, y + height);
        }
        return null;
    }

    private BoundingBox lineBox(JSONObject json) {
        Double x1 = firstNumber(json, "startX", "fromX");
        Double y1 = firstNumber(json, "startY", "fromY");
        Double x2 = firstNumber(json, "endX", "toX");
        Double y2 = firstNumber(json, "endY", "toY");
        if (x1 != null && y1 != null && x2 != null && y2 != null) {
            return normalized(x1, y1, x2, y2);
        }
        return null;
    }

    private BoundingBox quadBox(JSONObject json) {
        JSONArray quadPoints = firstArray(json, "quadPoints", "quads", "points");
        if (quadPoints == null || quadPoints.size() < 4) {
            return null;
        }
        return arrayBox(quadPoints);
    }

    private BoundingBox arrayBox(JSONArray array) {
        if (array == null || array.isEmpty()) {
            return null;
        }
        List<Double> numbers = new ArrayList<>();
        for (Object item : array) {
            if (item instanceof Number number) {
                numbers.add(number.doubleValue());
            }
        }
        if (numbers.size() >= 4 && numbers.size() % 2 == 0) {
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
            return normalized(minX, minY, maxX, maxY);
        }
        return null;
    }

    private Double firstNumber(JSONObject json, String... keys) {
        for (String key : keys) {
            Object value = json.get(key);
            if (value instanceof Number number) {
                return number.doubleValue();
            }
        }
        return null;
    }

    private JSONArray firstArray(JSONObject json, String... keys) {
        for (String key : keys) {
            Object value = json.get(key);
            if (value instanceof JSONArray array) {
                return array;
            }
        }
        return null;
    }

    private BoundingBox normalized(double x1, double y1, double x2, double y2) {
        return new BoundingBox(null, Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2));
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
