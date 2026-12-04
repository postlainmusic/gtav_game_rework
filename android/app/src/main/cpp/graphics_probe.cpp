#include <jni.h>
#include <vulkan/vulkan.h>
#include <cstring>
#include <sstream>
#include <string>
#include <vector>
namespace {
void quoted(std::ostringstream& stream,const char* text) {
    stream<<'"';
    for(const unsigned char* p=reinterpret_cast<const unsigned char*>(text);*p;++p) {
        unsigned char c=*p;
        if(c=='"'||c=='\\')stream<<'\\'<<static_cast<char>(c);
        else if(c<32)stream<<'?';
        else stream<<static_cast<char>(c);
    }
    stream<<'"';
}
std::string version(uint32_t value) {
    return std::to_string(VK_VERSION_MAJOR(value))+"."+
        std::to_string(VK_VERSION_MINOR(value))+"."+
        std::to_string(VK_VERSION_PATCH(value));
}
}
extern "C" JNIEXPORT jstring JNICALL
Java_com_postlain_gtavintelligence_NativeGraphics_probeNative(JNIEnv* env,jclass) {
    VkApplicationInfo app{};
    app.sType=VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app.pApplicationName="GTA V Rework Capability Probe";
    app.applicationVersion=VK_MAKE_VERSION(0,7,0);
    app.pEngineName="GTA V Rework";
    app.engineVersion=VK_MAKE_VERSION(0,7,0);
    app.apiVersion=VK_API_VERSION_1_0;
    VkInstanceCreateInfo ci{};
    ci.sType=VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    ci.pApplicationInfo=&app;
    VkInstance instance=VK_NULL_HANDLE;
    VkResult created=vkCreateInstance(&ci,nullptr,&instance);
    std::ostringstream o;
    if(created!=VK_SUCCESS){
        o<<"{\"status\":\"instance_failed\",\"vk_result\":"<<static_cast<int>(created)<<"}";
        return env->NewStringUTF(o.str().c_str());
    }
    struct Guard{VkInstance inst;~Guard(){if(inst)vkDestroyInstance(inst,nullptr);}} guard{instance};
    uint32_t count=0;
    VkResult rc=vkEnumeratePhysicalDevices(instance,&count,nullptr);
    if(rc!=VK_SUCCESS||count==0){
        o<<"{\"status\":\"no_physical_device\",\"vk_result\":"<<static_cast<int>(rc)<<"}";
        return env->NewStringUTF(o.str().c_str());
    }
    if(count>16)count=16;
    std::vector<VkPhysicalDevice> dev(count);
    rc=vkEnumeratePhysicalDevices(instance,&count,dev.data());
    if(rc!=VK_SUCCESS&&rc!=VK_INCOMPLETE){
        o<<"{\"status\":\"enumeration_failed\",\"vk_result\":"<<static_cast<int>(rc)<<"}";
        return env->NewStringUTF(o.str().c_str());
    }
    o<<"{\"status\":\"probed\",\"devices\":[";
    for(uint32_t i=0;i<count;i++){
        VkPhysicalDeviceProperties p{};
        vkGetPhysicalDeviceProperties(dev[i],&p);
        uint32_t ext_count=0;
        bool swapchain=false,dynamic=false;
        if(vkEnumerateDeviceExtensionProperties(dev[i],nullptr,&ext_count,nullptr)==VK_SUCCESS
           &&ext_count<=4096){
            std::vector<VkExtensionProperties> ext(ext_count);
            if(ext_count==0||vkEnumerateDeviceExtensionProperties(
                 dev[i],nullptr,&ext_count,ext.data())==VK_SUCCESS){
                for(uint32_t k=0;k<ext_count;k++){
                    if(std::strcmp(ext[k].extensionName,"VK_KHR_swapchain")==0)swapchain=true;
                    if(std::strcmp(ext[k].extensionName,"VK_KHR_dynamic_rendering")==0)dynamic=true;
                }
            }
        }
        if(i)o<<',';
        o<<"{\"name\":";quoted(o,p.deviceName);
        o<<",\"api_version\":";quoted(o,version(p.apiVersion).c_str());
        o<<",\"vendor_id\":"<<p.vendorID<<",\"device_id\":"<<p.deviceID;
        o<<",\"driver_version_raw\":"<<p.driverVersion;
        o<<",\"swapchain_extension\":"<<(swapchain?"true":"false");
        const bool has_dynamic=VK_VERSION_MAJOR(p.apiVersion)>1 ||
            (VK_VERSION_MAJOR(p.apiVersion)==1&&VK_VERSION_MINOR(p.apiVersion)>=3)||
             dynamic;
        o<<",\"dynamic_rendering_advertised\":"<<(has_dynamic?"true":"false");
        o<<",\"recommended_path\":";
        quoted(o,has_dynamic?"dynamic_rendering_or_renderpass":"legacy_renderpass");
        o<<"}";
    }
    o<<"],\"renderer_implemented\":false}";
    return env->NewStringUTF(o.str().c_str());
}
