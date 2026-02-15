package com.yiread.base.result;

import com.yiread.base.err.ErrCode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "统一响应包装")
public class Result<T> {
    @Schema(description = "请求是否成功")
    private final boolean success;
    @Schema(description = "错误码，成功时为空")
    private final String errCode;
    @Schema(description = "错误信息，成功时为空")
    private final String errMsg;
    @Schema(description = "响应数据")
    private final T data;

    public String toString() {
        if (this.success) {
            return String.valueOf(this.data);
        } else {
            return "[" + this.errCode + "] " + this.errMsg;
        }
    }

    public static Result<Void> success() {
        return new Result<>(true, null, null, null);
    }

    public static <T> Result<T> success(T data) {
        return new Result<>(true, null, null, data);
    }

    public static <T> Result<T> fail(String errCode, String errMsg) {
        return new Result<>(false, errCode, errMsg, null);
    }

    public static <T> Result<T> fail(ErrCode errCode, Object... args) {
        return new Result<>(false, errCode.name(), errCode.template().formatted(args), null);
    }
}
