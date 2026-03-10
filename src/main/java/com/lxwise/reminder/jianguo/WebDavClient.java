package com.lxwise.reminder.jianguo;

import com.alibaba.fastjson.JSON;
import okhttp3.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class WebDavClient {

    private WebDavConfig config;
    private OkHttpClient client;
    private String auth;

    public WebDavClient(WebDavConfig config) {

        this.config = config;

        String token = config.getUsername() + ":" + config.getPassword();

        auth = "Basic " + Base64.getEncoder().encodeToString(token.getBytes());

        client = new OkHttpClient.Builder()
                .addInterceptor(new RetryInterceptor())
                .build();
    }

    /***
     * 构建请求
     * @param path
     * @return
     */
    private Request.Builder builder(String path) {

        return new Request.Builder()
                .url(config.getBaseUrl() + path)
                .header("Authorization", auth);
    }

    /**
     * 上传文件
     * @param remotePath
     * @param file
     * @throws Exception
     */
    public void upload(String remotePath, File file) throws Exception {

        RequestBody body =
                RequestBody.create(file, MediaType.parse("application/octet-stream"));

        Request request = builder(remotePath)
                .put(body)
                .build();

        Response response = client.newCall(request).execute();

        if (!response.isSuccessful()) {
            throw new RuntimeException("upload fail " + response);
        }
    }

    /**
     * 下载文件
     * @param remotePath
     * @param localPath
     * @throws Exception
     */
    public void download(String remotePath,String localPath) throws Exception {

        File file = new File(localPath);

        long exist = file.exists()?file.length():0;

        Request.Builder req = builder(remotePath);

        if(exist>0){
            req.header("Range","bytes="+exist+"-");
        }

        Response response = client.newCall(req.get().build()).execute();

        InputStream in = response.body().byteStream();

        FileOutputStream out = new FileOutputStream(file,true);

        byte[] buf = new byte[8192];

        int len;

        while((len=in.read(buf))!=-1){

            out.write(buf,0,len);
        }

        out.close();
        in.close();
    }

    /**
     * 删除文件
     * @param path
     * @throws Exception
     */
    public void delete(String path) throws Exception {

        Request request = builder(path)
                .delete()
                .build();

        Response response = client.newCall(request).execute();

        if(!response.isSuccessful()){
            throw new RuntimeException("delete fail");
        }
    }

    /**
     * 创建目录
     * @param path
     * @throws Exception
     */
    public void mkdir(String path) throws Exception {

        Request request = builder(path)
                .method("MKCOL",RequestBody.create(new byte[0]))
                .build();

        Response response = client.newCall(request).execute();

        System.out.println("响应信息 \n"+ JSON.toJSONString( response));
        if(response.code()!=201 && response.code()!=405){
            throw new RuntimeException("mkdir fail");
        }
    }

    /**
     * 列出目录
     * @param path
     * @return
     * @throws Exception
     */
    public List<WebDavFile> list(String path) throws Exception {

        String xml = """
            <?xml version="1.0"?>
            <propfind xmlns="DAV:">
              <prop>
                <displayname/>
                <getcontentlength/>
                <getetag/>
              </prop>
            </propfind>
        """;

        RequestBody body =
                RequestBody.create(xml,MediaType.parse("text/xml"));

        Request request = builder(path)
                .method("PROPFIND",body)
                .header("Depth","1")
                .build();

        Response response = client.newCall(request).execute();

        String result = response.body().string();

        return WebDavUtils.parseList(result);
    }


    /**
     * 同步目录
     * @param localDir
     * @param remoteDir
     * @throws Exception
     */
    public void syncDirectory(File localDir, String remoteDir) throws Exception {

        if (!localDir.exists() || !localDir.isDirectory()) {
            return;
        }

        mkdir(remoteDir);

        Map<String, WebDavFile> remoteIndex = new HashMap<>();

        for (WebDavFile f : list(remoteDir)) {
            remoteIndex.put(f.getName(), f);
        }

        File[] files = localDir.listFiles();

        if (files == null) return;

        for (File file : files) {

            String remotePath = remoteDir + "/" + file.getName();

            if (file.isDirectory()) {

                syncDirectory(file, remotePath);
                continue;
            }

            WebDavFile remote = remoteIndex.get(file.getName());


            if (remote != null) {

                long length = file.length();
                if (remote.getSize() == length ) {
                    continue;
                }
            }

            System.out.println("上传文件: " + file.getName());
            upload(remotePath, file);

        }
    }

}