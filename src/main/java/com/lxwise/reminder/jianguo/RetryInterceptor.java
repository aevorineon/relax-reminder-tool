package com.lxwise.reminder.jianguo;

import okhttp3.Interceptor;
import okhttp3.Response;

import java.io.IOException;

public class RetryInterceptor implements Interceptor {

    private int retryCount = 3;

    @Override
    public Response intercept(Chain chain) throws IOException {

        Response response = null;
        int tryCount = 0;

        while (tryCount < retryCount) {

            try {
                response = chain.proceed(chain.request());

                if (response.isSuccessful()) {
                    return response;
                }

            } catch (Exception e) {

                if (tryCount >= retryCount) {
                    throw e;
                }
            }

            tryCount++;
        }

        return response;
    }
}