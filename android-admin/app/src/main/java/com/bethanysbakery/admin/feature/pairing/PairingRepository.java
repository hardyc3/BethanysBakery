package com.bethanysbakery.admin.feature.pairing;

import com.bethanysbakery.admin.core.network.ApiCallResult;
import com.bethanysbakery.admin.core.network.PairDeviceResponse;
import com.bethanysbakery.admin.core.security.KeyMaterial;

public interface PairingRepository {
    ApiCallResult<PairDeviceResponse> pair(PairingInput input, KeyMaterial keyMaterial, String deviceName);
}
