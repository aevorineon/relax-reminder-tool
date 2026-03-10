package com.lxwise.reminder.jianguo;

import org.dom4j.*;

import java.util.*;

/**
 * WebDav 文件列表解析工具类
 */
public class WebDavUtils {

    public static List<WebDavFile> parseList(String xml) throws Exception {

        List<WebDavFile> list = new ArrayList<>();

        Document doc = DocumentHelper.parseText(xml);

        Element root = doc.getRootElement();

        for (Iterator<?> it = root.elementIterator(); it.hasNext();) {

            Element response = (Element) it.next();

            if (!response.getName().equalsIgnoreCase("response")) {
                continue;
            }

            String href = null;
            String name = null;
            long size = 0;

            for (Iterator<?> rIt = response.elementIterator(); rIt.hasNext();) {

                Element child = (Element) rIt.next();

                if ("href".equalsIgnoreCase(child.getName())) {
                    href = child.getTextTrim();
                }

                if ("propstat".equalsIgnoreCase(child.getName())) {

                    Element prop = child.element("prop");

                    if (prop != null) {

                        name = prop.elementTextTrim("displayname");

                        String sizeStr = prop.elementTextTrim("getcontentlength");

                        if (sizeStr != null && !sizeStr.isEmpty()) {
                            size = Long.parseLong(sizeStr);
                        }
                    }
                }
            }

            if (href == null || name == null) {
                continue;
            }

            // 过滤当前目录
            if (href.endsWith("/" + name + "/")) {
                continue;
            }

            WebDavFile file = new WebDavFile();

            file.setName(name);
            file.setPath(href);
            file.setSize(size);

            list.add(file);
        }

        return list;
    }
}