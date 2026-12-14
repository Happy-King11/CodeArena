package com.codearena.codearenabackendjudgeservice.judge.codesandbox.impl;

import com.codearena.codearenabackendjudgeservice.judge.codesandbox.CodeSandbox;
import com.codearena.codearenabackendmodel.model.codesandbox.ExecuteCodeRequest;
import com.codearena.codearenabackendmodel.model.codesandbox.ExecuteCodeResponse;
import com.codearena.codearenabackendcommon.common.ErrorCode;
import com.codearena.codearenabackendcommon.exception.BusinessException;
import cn.hutool.http.HttpUtil;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class RemoteCodeSandbox implements CodeSandbox {

    private final String url;
    private final String secret;
    private final int timeout;

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest request) {
        try (HttpResponse response = HttpUtil.createPost(url).header("auth", secret)
                .timeout(timeout).body(JSONUtil.toJsonStr(request)).execute()) {
            if (!response.isOk()) {
                throw new BusinessException(ErrorCode.API_REQUEST_ERROR, "沙箱响应异常");
            }
            return JSONUtil.toBean(response.body(), ExecuteCodeResponse.class);
        }
    }
}
