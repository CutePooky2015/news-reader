package com.newsreader.app.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 分类 -> 新闻源列表。 */
public final class SourceRegistry {
    public static final String[] CATEGORIES = {"综合", "国际", "国内", "地方", "汽车", "体育", "科技", "财经", "视频", "娱乐"};

    private SourceRegistry() {
    }

    public static List<BaseSource> sourcesFor(String category, String province, String city) {
        List<BaseSource> list = new ArrayList<>();
        switch (category) {
            case "国际":
                list.addAll(Arrays.asList(new CctvSource(), new NetEaseSource(), new IfengSource(), new ZaobaoSource(),
                        new ChinanewsSource(), new SinaSource(), new ThePaperSource()));
                break;
            case "国内":
                list.addAll(Arrays.asList(new CctvSource(), new NetEaseSource(), new IfengSource(), new ZaobaoSource(),
                        new ChinanewsSource(), new SinaSource(), new ThePaperSource()));
                break;
            case "地方":
                list.add(new LocalSource(province, city));
                list.add(new CctvSource());
                break;
            case "科技":
                list.addAll(Arrays.asList(new CctvSource(), new NetEaseSource(), new IfengSource(),
                        new IthomeSource(), new SinaSource()));
                break;
            case "财经":
                list.addAll(Arrays.asList(new NetEaseSource(), new IfengSource(), new ZaobaoSource(), new SinaSource()));
                break;
            case "体育":
                list.addAll(Arrays.asList(new NetEaseSource(), new IfengSource(), new SinaSource(), new DongqiudiSource()));
                break;
            case "汽车":
                list.addAll(Arrays.asList(new NetEaseSource(), new SinaAutoSource(), new AutohomeSource()));
                break;
            case "娱乐":
                list.add(new EntertainmentSource());
                break;
            case "视频":
                list.add(new VideoSource());
                break;
            default:
                break;
        }
        return list;
    }
}
