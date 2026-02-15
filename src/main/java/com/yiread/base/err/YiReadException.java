package com.yiread.base.err;

import lombok.Getter;

@Getter
public class YiReadException extends RuntimeException {
    private final ErrCode errCode;

    public YiReadException(ErrCode errCode, Object... args) {
        super(formatErrorMessage(errCode, args));

        if (isLastArgException(args)) {
            super.initCause((Throwable) args[args.length - 1]);
        }

        this.errCode = errCode;
    }

    @Override
    public synchronized Throwable fillInStackTrace() {
        return this;
    }

    @Override
    public String toString() {
        return "[" + this.errCode + "] " + this.getMessage();
    }

    private static String formatErrorMessage(ErrCode errCode, Object... args) {
        if (isLastArgException(args)) {
            Object[] newArgs = new Object[args.length - 1];
            System.arraycopy(args, 0, newArgs, 0, newArgs.length);
            return errCode.template().formatted(newArgs);
        } else {
            return errCode.template().formatted(args);
        }
    }

    private static boolean isLastArgException(Object[] args) {
        return args.length > 0 && args[args.length - 1] instanceof Throwable;
    }
}
