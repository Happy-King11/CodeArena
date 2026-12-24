package com.codearena.codearenabackendjudgeservice.judge.codesandbox;


import com.codearena.codearenabackendjudgeservice.judge.codesandbox.impl.ExampleCodeSandbox;
import com.codearena.codearenabackendjudgeservice.judge.codesandbox.impl.RemoteCodeSandbox;
import com.codearena.codearenabackendjudgeservice.judge.codesandbox.impl.ThirdPartyCodeSandbox;

/**
 * 代码沙箱工厂（根据字符串参数创建指定的代码沙箱实例）
 */
public class CodeSandboxFactory {

    /**
     * 创建代码沙箱示例
     *
     * @param type 沙箱类型
     * @return
     */
    public static CodeSandbox newInstance(String type, String url, String secret, int timeout) {
        switch (type) {
            case "example":
                return new ExampleCodeSandbox();
            case "remote":
                return new RemoteCodeSandbox(url, secret, timeout);
            case "thirdParty":
                return new ThirdPartyCodeSandbox();
            default:
                throw new IllegalArgumentException("未知沙箱类型");
        }
    }
}
