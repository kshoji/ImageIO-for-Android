/*
 *  Licensed to the Apache Software Foundation (ASF) under one or more
 *  contributor license agreements.  See the NOTICE file distributed with
 *  this work for additional information regarding copyright ownership.
 *  The ASF licenses this file to You under the Apache License, Version 2.0
 *  (the "License"); you may not use this file except in compliance with
 *  the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
/**
 * @author Oleg V. Khaschansky
 *
 * Profile open/close/tag I/O via Little CMS 2 public API
 * (cmsOpenProfileFromMem, cmsSaveProfileToMem, cmsReadRawTag, cmsWriteRawTag).
 */

#include "cmmapi.h"
#include <lcms2_plugin.h>
#include <stdlib.h>
#include <string.h>

cmsHPROFILE cmmOpenProfile(LPBYTE dataPtr, DWORD dwSize) {
    cmsHPROFILE hProfile;
    cmsUInt32Number pfSize = 0;

    if (dataPtr == NULL || dwSize == 0) {
        return NULL;
    }

    hProfile = cmsOpenProfileFromMem(dataPtr, dwSize);
    if (hProfile == NULL) {
        return NULL;
    }

    /* Force a round-trip save so obviously corrupt profiles fail at open. */
    if (!cmsSaveProfileToMem(hProfile, NULL, &pfSize) ||
            pfSize < sizeof(cmsICCHeader)) {
        cmsCloseProfile(hProfile);
        return NULL;
    }

    return hProfile;
}

LCMSBOOL cmmCloseProfile(cmsHPROFILE hProfile) {
    return cmsCloseProfile(hProfile);
}

size_t cmmGetProfileSize(cmsHPROFILE hProfile) {
    cmsUInt32Number pfSize = 0;
    if (!cmsSaveProfileToMem(hProfile, NULL, &pfSize)) {
        return 0;
    }
    return (size_t) pfSize;
}

void cmmGetProfile(cmsHPROFILE hProfile, LPBYTE data, size_t dataSize) {
    cmsUInt32Number pfSize = (cmsUInt32Number) dataSize;
    if (data == NULL || dataSize == 0) {
        return;
    }
    cmsSaveProfileToMem(hProfile, data, &pfSize);
}

LCMSBOOL cmmGetProfileHeader(cmsHPROFILE hProfile, LPBYTE data, size_t size) {
    cmsUInt32Number pfSize = 0;
    cmsUInt8Number *pfBuffer;
    cmsBool status = FALSE;
    size_t n;

    if (data == NULL || size == 0) {
        return FALSE;
    }
    if (!cmsSaveProfileToMem(hProfile, NULL, &pfSize) ||
            pfSize < sizeof(cmsICCHeader)) {
        return FALSE;
    }

    pfBuffer = (cmsUInt8Number *) malloc(pfSize);
    if (pfBuffer == NULL) {
        return FALSE;
    }

    if (cmsSaveProfileToMem(hProfile, pfBuffer, &pfSize)) {
        n = size < sizeof(cmsICCHeader) ? size : sizeof(cmsICCHeader);
        memcpy(data, pfBuffer, n);
        status = TRUE;
    }
    free(pfBuffer);
    return status;
}

LCMSBOOL cmmSetProfileHeader(cmsHPROFILE hProfile, LPBYTE data) {
    cmsICCHeader pfHeader;
    cmsUInt64Number attributes;

    if (data == NULL) {
        return FALSE;
    }

    memcpy(&pfHeader, data, sizeof(cmsICCHeader));

    cmsSetHeaderFlags(hProfile, _cmsAdjustEndianess32(pfHeader.flags));
    cmsSetHeaderManufacturer(hProfile, _cmsAdjustEndianess32((cmsUInt32Number) pfHeader.manufacturer));
    cmsSetHeaderModel(hProfile, _cmsAdjustEndianess32(pfHeader.model));
    _cmsAdjustEndianess64(&attributes, &pfHeader.attributes);
    cmsSetHeaderAttributes(hProfile, attributes);
    cmsSetHeaderProfileID(hProfile, (cmsUInt8Number *) &(pfHeader.profileID));
    cmsSetHeaderRenderingIntent(hProfile, _cmsAdjustEndianess32(pfHeader.renderingIntent));
    cmsSetPCS(hProfile, (cmsColorSpaceSignature) _cmsAdjustEndianess32((cmsUInt32Number) pfHeader.pcs));
    cmsSetColorSpace(hProfile, (cmsColorSpaceSignature) _cmsAdjustEndianess32((cmsUInt32Number) pfHeader.colorSpace));
    cmsSetDeviceClass(hProfile, (cmsProfileClassSignature) _cmsAdjustEndianess32((cmsUInt32Number) pfHeader.deviceClass));
    cmsSetEncodedICCversion(hProfile, _cmsAdjustEndianess32(pfHeader.version));

    return TRUE;
}

LCMSBOOL cmmGetProfileElement(
        cmsHPROFILE hProfile,
        cmsTagSignature sig,
        LPBYTE data,
        size_t *dataSize) {
    cmsUInt32Number tagSize;
    cmsUInt32Number toRead;

    if (data == NULL || dataSize == NULL) {
        return FALSE;
    }
    if (!cmsIsTag(hProfile, sig)) {
        return FALSE;
    }

    tagSize = cmsReadRawTag(hProfile, sig, NULL, 0);
    if (tagSize == 0) {
        return FALSE;
    }

    toRead = (cmsUInt32Number) (*dataSize < tagSize ? *dataSize : tagSize);
    if (cmsReadRawTag(hProfile, sig, data, toRead) != toRead) {
        return FALSE;
    }
    *dataSize = toRead;
    return TRUE;
}

long cmmGetProfileElementSize(cmsHPROFILE hProfile, cmsTagSignature sig) {
    cmsUInt32Number tagSize;

    if (!cmsIsTag(hProfile, sig)) {
        return -1;
    }
    tagSize = cmsReadRawTag(hProfile, sig, NULL, 0);
    if (tagSize == 0) {
        return -1;
    }
    return (long) tagSize;
}

LCMSBOOL cmmSetProfileElement(cmsHPROFILE hProfile, cmsTagSignature sig, LPVOID data, size_t size) {
    if (size == 0 || data == NULL) {
        return FALSE;
    }
    return cmsWriteRawTag(hProfile, sig, data, (cmsUInt32Number) size);
}
