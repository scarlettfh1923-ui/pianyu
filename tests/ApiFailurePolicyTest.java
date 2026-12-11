package com.pianyu.notes;
public final class ApiFailurePolicyTest {
 public static void main(String[] args){
  for(int code:new int[]{408,429,500,503,504})if(!ApiFailurePolicy.retryable(code))throw new AssertionError(code);
  for(int code:new int[]{400,401,402,403,404,413,422})if(ApiFailurePolicy.retryable(code))throw new AssertionError(code);
  if(!ApiFailurePolicy.message(402,"").contains("余额"))throw new AssertionError();
  if(!ApiFailurePolicy.message(429,"").contains("重试"))throw new AssertionError();
  if(ApiFailurePolicy.safeDetail("x".repeat(400)).length()>161)throw new AssertionError();
  System.out.println("PASS API failure policy");
 }
}
