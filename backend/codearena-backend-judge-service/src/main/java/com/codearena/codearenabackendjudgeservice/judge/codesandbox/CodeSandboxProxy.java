package com.codearena.codearenabackendjudgeservice.judge.codesandbox;

import com.codearena.codearenabackendmodel.model.codesandbox.ExecuteCodeRequest;
import com.codearena.codearenabackendmodel.model.codesandbox.ExecuteCodeResponse;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class CodeSandboxProxy implements CodeSandbox {

    private final CodeSandbox codeSandbox;

    public CodeSandboxProxy(CodeSandbox codeSandbox) {
        this.codeSandbox = codeSandbox;
    }

    @Override
    public ExecuteCodeResponse executeCode(ExecuteCodeRequest executeCodeRequest) {
        log.debug("开始执行沙箱");
        ExecuteCodeResponse executeCodeResponse = codeSandbox.executeCode(executeCodeRequest);
        log.debug("沙箱执行结束");
        return executeCodeResponse;
    }
}
