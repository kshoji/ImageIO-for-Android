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
 * Multiprofile transform wrapper for Little CMS 2.
 * Profiles stay owned by Java ICC_Profile; this object only holds pointers
 * and a cached cmsHTRANSFORM rebuilt when I/O pixel formats change.
 */

#include "cmmapi.h"
#include <stdlib.h>
#include <string.h>

#define CMM_MAX_PROFILES 255

struct CmmXform {
    cmsHPROFILE *profiles;
    int nProfiles;
    int intent;
    cmsHTRANSFORM xform;
    cmsUInt32Number inFmt;
    cmsUInt32Number outFmt;
};

static int expandProfileList(cmsHPROFILE src[], int nSrc, cmsHPROFILE dst[], int dstCap) {
    int i;
    int n = 0;

    for (i = 0; i < nSrc; i++) {
        cmsProfileClassSignature cls;
        cmsColorSpaceSignature cs;

        if (n >= dstCap) {
            return -1;
        }
        cls = cmsGetDeviceClass(src[i]);
        if (cls == cmsSigNamedColorClass || cls == cmsSigLinkClass) {
            return -1;
        }
        dst[n++] = src[i];

        /* Middle device profiles must appear twice (in then out of PCS). */
        if (nSrc > 2 && i != 0 && i != nSrc - 1) {
            cs = cmsGetColorSpace(src[i]);
            if (cs != cmsSigXYZData && cs != cmsSigLabData) {
                if (n >= dstCap) {
                    return -1;
                }
                dst[n++] = src[i];
            }
        }
    }
    return n;
}

CmmXform *cmmCreateMultiprofileTransform(cmsHPROFILE hProfiles[], int nProfiles, int Intent) {
    CmmXform *xf;
    cmsHPROFILE scratch[CMM_MAX_PROFILES * 2];

    if (hProfiles == NULL || nProfiles < 1 || nProfiles > CMM_MAX_PROFILES) {
        return NULL;
    }
    if (expandProfileList(hProfiles, nProfiles, scratch, CMM_MAX_PROFILES * 2) < 0) {
        return NULL;
    }

    xf = (CmmXform *) malloc(sizeof(CmmXform));
    if (xf == NULL) {
        return NULL;
    }
    memset(xf, 0, sizeof(CmmXform));

    xf->profiles = (cmsHPROFILE *) malloc(sizeof(cmsHPROFILE) * (size_t) nProfiles);
    if (xf->profiles == NULL) {
        free(xf);
        return NULL;
    }
    memcpy(xf->profiles, hProfiles, sizeof(cmsHPROFILE) * (size_t) nProfiles);
    xf->nProfiles = nProfiles;
    xf->intent = Intent;
    xf->xform = NULL;
    xf->inFmt = 0;
    xf->outFmt = 0;
    return xf;
}

void cmmDeleteTransform(CmmXform *xf) {
    if (xf == NULL) {
        return;
    }
    if (xf->xform != NULL) {
        cmsDeleteTransform(xf->xform);
        xf->xform = NULL;
    }
    free(xf->profiles);
    free(xf);
}

cmsHTRANSFORM cmmPrepareTransform(CmmXform *xf, cmsUInt32Number inFmt, cmsUInt32Number outFmt) {
    cmsHPROFILE expanded[CMM_MAX_PROFILES * 2];
    int nExpanded;

    if (xf == NULL) {
        return NULL;
    }

    if (xf->xform != NULL && xf->inFmt == inFmt && xf->outFmt == outFmt) {
        return xf->xform;
    }

    nExpanded = expandProfileList(xf->profiles, xf->nProfiles, expanded, CMM_MAX_PROFILES * 2);
    if (nExpanded < 1) {
        return NULL;
    }

    if (xf->xform != NULL) {
        cmsDeleteTransform(xf->xform);
        xf->xform = NULL;
    }

    xf->xform = cmsCreateMultiprofileTransform(
            expanded,
            (cmsUInt32Number) nExpanded,
            inFmt,
            outFmt,
            (cmsUInt32Number) xf->intent,
            0);
    if (xf->xform == NULL) {
        xf->inFmt = 0;
        xf->outFmt = 0;
        return NULL;
    }
    xf->inFmt = inFmt;
    xf->outFmt = outFmt;
    return xf->xform;
}
