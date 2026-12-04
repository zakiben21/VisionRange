package com.visionrange.app;

import android.content.Context;
import android.hardware.camera2.*;
import android.os.Build;
import java.util.*;

final class CameraReport {
    static String describe(Context context) {
        StringBuilder s=new StringBuilder(Build.MANUFACTURER+" "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE+" (API "+Build.VERSION.SDK_INT+")\n\n");
        CameraManager manager=(CameraManager)context.getSystemService(Context.CAMERA_SERVICE);
        try {
            Set<String> ids=new LinkedHashSet<>(Arrays.asList(manager.getCameraIdList()));
            Set<String> publicIds=new LinkedHashSet<>(ids);
            if(Build.VERSION.SDK_INT>=28) for(String id:publicIds) ids.addAll(manager.getCameraCharacteristics(id).getPhysicalCameraIds());
            for(String id:ids){
                s.append("Camera ").append(id).append(publicIds.contains(id)?" (public)\n":" (physical)\n");
                try {
                    CameraCharacteristics c=manager.getCameraCharacteristics(id);
                    Integer face=c.get(CameraCharacteristics.LENS_FACING);
                    s.append("Facing: ").append(face==null?"unknown":face==CameraCharacteristics.LENS_FACING_BACK?"rear":face==CameraCharacteristics.LENS_FACING_FRONT?"front":"external").append('\n');
                    s.append("Focal lengths mm: ").append(Arrays.toString(c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS))).append('\n');
                    s.append("Apertures: ").append(Arrays.toString(c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES))).append('\n');
                    s.append("Intrinsics: ").append(Arrays.toString(c.get(CameraCharacteristics.LENS_INTRINSIC_CALIBRATION))).append('\n');
                    s.append("Pose translation m: ").append(Arrays.toString(c.get(CameraCharacteristics.LENS_POSE_TRANSLATION))).append('\n');
                    s.append("Pose rotation: ").append(Arrays.toString(c.get(CameraCharacteristics.LENS_POSE_ROTATION))).append('\n');
                    if(Build.VERSION.SDK_INT>=28){
                        s.append("Physical IDs: ").append(c.getPhysicalCameraIds()).append('\n');
                        s.append("Sync type: ").append(c.get(CameraCharacteristics.LOGICAL_MULTI_CAMERA_SENSOR_SYNC_TYPE)).append('\n');
                        s.append("Distortion: ").append(Arrays.toString(c.get(CameraCharacteristics.LENS_DISTORTION))).append('\n');
                        s.append("Pose reference: ").append(c.get(CameraCharacteristics.LENS_POSE_REFERENCE)).append('\n');
                    }
                    s.append("Capabilities: ").append(Arrays.toString(c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES))).append("\n\n");
                }catch(Exception e){s.append("Metadata unavailable: ").append(e.getMessage()).append("\n\n");}
            }
            if(Build.VERSION.SDK_INT>=30) s.append("Concurrent public camera combinations: ").append(manager.getConcurrentCameraIds()).append('\n');
        } catch(Exception e){s.append("Camera report error: ").append(e.getMessage());}
        return s.append("\nMetadata alone does not prove two physical streams can run together. This version does not open a stereo session.").toString();
    }
}
