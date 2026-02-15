package com.yiread.infra.wechat;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Slf4j
@Component
public class WxProxy {
    private static final String WX_APP_ID = "wxece1609e97f4304d";
    private static final String WX_APP_SECRET = "eea4cf4fa3b020ccf2307c43ecf84916";

    private final String wxLoginCallbackUrl;

    public WxProxy(@Value("${wx.login.callback.url}") String wxLoginCallbackUrl) {
        this.wxLoginCallbackUrl = wxLoginCallbackUrl;
    }

    public WxLoginParams buildWxLoginQrCodeUrl() {
        return new WxLoginParams(
                WX_APP_ID,
                this.wxLoginCallbackUrl,
                "" + System.currentTimeMillis());
    }

    public record WxLoginParams(
            String appId,
            String redirectUri,
            String state
    ) {
    }

    public WxUserInfo parseWxLoginCallback(String code) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            // 用 code 换 token
            String accessTokenUrl = "https://api.weixin.qq.com/sns/oauth2/access_token" +
                    "?appid=" + WX_APP_ID +
                    "&secret=" + WX_APP_SECRET +
                    "&code=" + code +
                    "&grant_type=authorization_code";
            log.info("wx:access_token {}", accessTokenUrl);

            HttpResponse<String> accessTokenResp = client.send(HttpRequest.newBuilder()
                            .uri(URI.create(accessTokenUrl))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            JSONObject accessTokenJson = this.parseWxResponse(accessTokenResp);
            String accessToken = accessTokenJson.getString("access_token");
            String refreshToken = accessTokenJson.getString("refresh_token");
            String expiresSeconds = accessTokenJson.getString("expires_in");
            String openId = accessTokenJson.getString("openid");

            // 获取用户信息
            String userInfoUrl = "https://api.weixin.qq.com/sns/userinfo" +
                    "?access_token=" + accessToken +
                    "&openid=" + openId +
                    "&lang=zh_CN";
            log.info("wx:user_info {}", userInfoUrl);

            HttpResponse<String> userInfoResp = client.send(HttpRequest.newBuilder()
                            .uri(URI.create(userInfoUrl))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            JSONObject userInfoJson = this.parseWxResponse(userInfoResp);
            String unionId = userInfoJson.getString("unionid");
            String nick = userInfoJson.getString("nickname");
            String avatar = userInfoJson.getString("headimgurl");

            return new WxUserInfo(
                    unionId,
                    nick,
                    avatar,
                    accessToken,
                    refreshToken,
                    Integer.parseInt(expiresSeconds));
        } catch (YiReadException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("微信登录回调失败", ex);
            throw new YiReadException(ErrCodes.WX_LOGIN_ERROR);
        }
    }

    private JSONObject parseWxResponse(HttpResponse<String> wxResp) {
        if (wxResp.statusCode() != 200) {
            log.error("wx status code {}", wxResp.statusCode());
            throw new YiReadException(ErrCodes.WX_LOGIN_ERROR);
        }

        String wxRespStr = wxResp.body();
        JSONObject wxRespJson;
        try {
            wxRespJson = JSON.parseObject(wxRespStr);
        } catch (Exception ex) {
            log.error("wx parse json error. {}", wxRespStr, ex);
            throw new YiReadException(ErrCodes.WX_LOGIN_ERROR);
        }

        if (wxRespJson.containsKey("errcode")) {
            String errCode = wxRespJson.getString("errcode");
            String errMsg = wxRespJson.getString("errmsg");
            log.error("wx error. errCode: {}, errMsg: {}", errCode, errMsg);
            throw new YiReadException(ErrCodes.WX_LOGIN_ERROR);
        }

        return wxRespJson;
    }

    public record WxUserInfo(
            String unionId,
            String nick,
            String avatar,
            String accessToken,
            String refreshToken,
            int expiresSeconds
    ) {
    }
}
