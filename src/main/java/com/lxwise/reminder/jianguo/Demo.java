package com.lxwise.reminder.jianguo;

import java.io.File;
import java.util.List;

public class Demo {

    public static void main(String[] args) throws Exception {

        WebDavConfig config =
                new WebDavConfig(
                        "https://dav.jianguoyun.com/dav/",
                        "",
                        ""
                );

        WebDavClient client = new WebDavClient(config);

//        client.mkdir("backup/");

//        client.upload("backup/test.txt",new File("D:/test.txt"));
//
//        client.download("backup/test.txt","D:/test123.txt");
//
        List<WebDavFile> files = client.list("backup/");

        for(WebDavFile f:files){
            System.out.println(f.getPath());
        }

//        File localDir = new File("D:/backup");
//
//        client.syncDirectory(localDir, "backup");

//        client.delete("backup/test.txt");
//        client.delete("backup/test123.txt");
    }
}