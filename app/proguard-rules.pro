# Keep VPN profile model fields
-keep class com.glassvpn.ovpn.data.** { *; }

# Keep embedded OpenVPN engine classes accessed via reflection/AIDL/JNI
-keep class de.blinkt.openvpn.VpnProfile { *; }
-keep class de.blinkt.openvpn.core.ConfigParser { *; }
-keep class de.blinkt.openvpn.core.ConfigParser$ConfigParseError { *; }
-keep class de.blinkt.openvpn.core.ConnectionStatus { *; }
-keep class de.blinkt.openvpn.core.IOpenVPNServiceInternal { *; }
-keep class de.blinkt.openvpn.core.IOpenVPNServiceInternal$Stub { *; }
-keep class de.blinkt.openvpn.core.OpenVPNService { *; }
-keep class de.blinkt.openvpn.core.ProfileManager { *; }
-keep class de.blinkt.openvpn.core.VPNLaunchHelper { *; }
-keep class de.blinkt.openvpn.core.VpnStatus { *; }
-keep class de.blinkt.openvpn.core.VpnStatus$ByteCountListener { *; }
-keep class de.blinkt.openvpn.core.VpnStatus$StateListener { *; }
-keep class de.blinkt.openvpn.core.VpnStatus$LogListener { *; }
-keep class de.blinkt.openvpn.core.NativeUtils { *; }
-keep class de.blinkt.openvpn.core.keepVPNAlive { *; }
-keep class de.blinkt.openvpn.utils.** { *; }
-dontwarn org.spongycastle.**
