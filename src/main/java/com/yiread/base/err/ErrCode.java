package com.yiread.base.err;

public interface ErrCode {

    String name();

    String template();

    ShowErrMsgToUser showErrMsgToUser();
}
