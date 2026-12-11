package com.pianyu.notes;
/** Safe, actionable API errors; never logs request bodies or credentials. */
final class ApiFailurePolicy {
    private ApiFailurePolicy(){}
    static boolean retryable(int status){return status==408||status==429||status==500||status==503||status==504;}
    static String safeDetail(String detail){
        if(detail==null)return "";
        String clean=detail.replaceAll("[\\r\\n\\t]+"," ").trim();
        return clean.length()>160?clean.substring(0,160)+"…":clean;
    }
    static String message(int code,String detail){
        String hint;
        switch(code){
            case 400:case 422:hint="请求参数不兼容，请检查模型及接口设置";break;
            case 401:hint="API Key 无效，请在「我的」重新配置";break;
            case 402:hint="API账户余额不足，请检查余额";break;
            case 403:hint="请求被服务端拒绝";break;
            case 404:hint="接口不存在或路径不正确，请检查服务版本";break;
            case 408:case 504:hint="请求超时，请稍后重试或缩短输入";break;
            case 413:hint="上传内容过大，请缩短录音或文本";break;
            case 429:hint="请求过于频繁，已尝试等待重试";break;
            case 500:case 503:hint="AI服务器暂时繁忙，已尝试重试";break;
            default:hint="请求未成功";
        }
        String safe=safeDetail(detail);
        return "DeepSeek HTTP "+code+"："+hint+(safe.isEmpty()?"":"（"+safe+"）");
    }
}
