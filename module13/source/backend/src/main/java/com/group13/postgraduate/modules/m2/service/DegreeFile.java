package com.group13.postgraduate.modules.m2.service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.springframework.web.multipart.MultipartFile;
import com.group13.postgraduate.common.api.ApiException;
import org.springframework.http.HttpStatus;

public record DegreeFile(String name,String type,byte[] bytes) {
    private static ApiException invalid(String why) {
        return new ApiException(HttpStatus.BAD_REQUEST,"INVALID_FILE",why);
    }
    public static DegreeFile read(MultipartFile file) {
        return parse(file,false);
    }
    public static DegreeFile readMaterial(MultipartFile file) {
        return parse(file,true);
    }
    private static DegreeFile parse(MultipartFile file,boolean material) {
        if (file==null || file.isEmpty() || file.getSize()>5*1024*1024) throw invalid("请选择 5 MB 以内的非空文件");
        String name=Objects.toString(file.getOriginalFilename(),"").strip();
        if (name.isEmpty() || name.length()>255 || name.contains("/") || name.contains("\\") || name.chars().anyMatch(Character::isISOControl))
            throw invalid("文件名无效，请重命名后再提交");
        try {
            byte[] data=file.getBytes();
            String ext=name.toLowerCase(Locale.ROOT);
            if (ext.endsWith(".pdf") && new String(data,0,Math.min(data.length,5),StandardCharsets.US_ASCII).equals("%PDF-"))
                return new DegreeFile(name,"application/pdf",data);
            if (ext.endsWith(".docx") && archive(data,"word/document.xml"))
                return new DegreeFile(name,"application/vnd.openxmlformats-officedocument.wordprocessingml.document",data);
            if (material) {
                String type=materialType(ext,data);
                if (type!=null) return new DegreeFile(name,type,data);
                throw invalid("补充材料的格式或文件内容不符合要求");
            }
        } catch (IOException e) { throw invalid("无法读取文档，请重新选择文件"); }
        throw invalid("请选择有效的 PDF 或 Word（.docx）文档");
    }
    private static String materialType(String name,byte[] data) throws IOException {
        if (name.endsWith(".xlsx") && archive(data,"xl/workbook.xml"))
            return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
        if (name.endsWith(".pptx") && archive(data,"ppt/presentation.xml"))
            return "application/vnd.openxmlformats-officedocument.presentationml.presentation";
        if (name.endsWith(".zip") && archive(data,null)) return "application/zip";
        if (name.endsWith(".png") && Arrays.equals(Arrays.copyOf(data,8),new byte[]{(byte)137,80,78,71,13,10,26,10})) return "image/png";
        if ((name.endsWith(".jpg") || name.endsWith(".jpeg")) && data.length>3 && data[0]==(byte)255 && data[1]==(byte)216 && data[2]==(byte)255) return "image/jpeg";
        if (name.endsWith(".txt") || name.endsWith(".csv")) {
            for (byte value : data) if (value==0) return null;
            return name.endsWith(".csv") ? "text/csv" : "text/plain";
        }
        return null;
    }
    private static boolean archive(byte[] data,String requiredEntry) throws IOException {
        boolean document=false, manifest=false, hasFile=false;
        int total=0,entries=0;
        byte[] buffer=new byte[8192];
        try (var zip=new ZipInputStream(new ByteArrayInputStream(data))) {
            for (ZipEntry entry;(entry=zip.getNextEntry())!=null;) {
                if (++entries>4096) return false;
                for (int read;(read=zip.read(buffer))!=-1;) {
                    total+=read;
                    if (total>64*1024*1024) return false;
                }
                hasFile |= !entry.isDirectory();
                document |= entry.getName().equals(requiredEntry);
                manifest |= entry.getName().equals("[Content_Types].xml");
            }
        }
        return requiredEntry==null ? hasFile : document && manifest;
    }
    public String digest() {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
