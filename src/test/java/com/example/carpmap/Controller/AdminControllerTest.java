package com.example.carpmap.Controller;

import com.example.carpmap.Models.DTO.Profile.ProfileAllDTO;
import com.example.carpmap.Models.DTO.Profile.ProfileChangeRoleDTO;
import com.example.carpmap.Models.DTO.Profile.ProfileEditDTO;
import com.example.carpmap.Models.DTO.Profile.ProfileInfoDTO;
import com.example.carpmap.Models.Enums.RoleType;
import com.example.carpmap.Service.IpAddressService;
import com.example.carpmap.Service.ProfileService;
import com.example.carpmap.Service.ServerInfoService;
import com.example.carpmap.Utility.AppInfo;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.BindingResult;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.servlet.ModelAndView;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.NetworkIF;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private ProfileService profileService;

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private SystemInfo systemInfo;

    @Mock
    private ServerInfoService serverInfoService;

    @Mock
    private IpAddressService ipAddressService;

    @Mock
    private AppInfo appInfo;

    @Mock
    private HttpServletRequest request;

    @Mock
    private UserDetails userDetails;

    @Mock
    private BindingResult bindingResult;

    @Mock
    private HardwareAbstractionLayer hardware;

    @Mock
    private CentralProcessor processor;

    @Mock
    private CentralProcessor.ProcessorIdentifier processorIdentifier;

    @Mock
    private NetworkIF networkIF;

    @InjectMocks
    private AdminController adminController;

    private ProfileInfoDTO profileInfoDTO;
    private ProfileEditDTO profileEditDTO;

    @BeforeEach
    void setUp() {
        profileInfoDTO = new ProfileInfoDTO();
        profileInfoDTO.setId(1L);
        profileInfoDTO.setUsername("testUser");

        profileEditDTO = new ProfileEditDTO();
        profileEditDTO.setId(1L);
    }

    @Test
    void detailsById_ShouldReturnProfileViewWithExpectedModelAttributes() {
        when(profileService.findProfileById(1L)).thenReturn(profileInfoDTO);
        when(profileService.mapInfoDtoToEditDTO(profileInfoDTO)).thenReturn(profileEditDTO);
        when(request.getRequestURI()).thenReturn("/admin/details/byId/1");

        ModelAndView result = adminController.detailsById(1L);

        assertEquals("profile", result.getViewName());
        assertEquals("/admin/details/byId/1", result.getModel().get("url"));
        assertEquals("profile-overview", result.getModel().get("activeTab"));
        assertSame(profileInfoDTO, result.getModel().get("profileInfoDTO"));
        assertSame(profileEditDTO, result.getModel().get("profileEditDTO"));

        Object newPasswordDTO = result.getModel().get("profileNewPasswordDTO");
        assertInstanceOf(com.example.carpmap.Models.DTO.Profile.ProfileNewPasswordDTO.class, newPasswordDTO);
        assertEquals(1L, ((com.example.carpmap.Models.DTO.Profile.ProfileNewPasswordDTO) newPasswordDTO).getId());
    }

    @Test
    void changeUserRoles_ShouldChangeRoles_WhenPrincipalIsAdminAndBindingHasNoErrors() {
        ProfileChangeRoleDTO roleDTO = createRoleDTO();
        doReturn(authorities("ROLE_ADMIN")).when(userDetails).getAuthorities();
        when(bindingResult.hasErrors()).thenReturn(false);

        ModelAndView result = adminController.changeUserRoles(roleDTO, 1L, userDetails, bindingResult);

        assertEquals("redirect:/admin/details/byId/1", result.getViewName());
        verify(profileService).changeRoles(roleDTO);
    }

    @Test
    void changeUserRoles_ShouldNotChangeRoles_WhenPrincipalIsNotAdmin() {
        ProfileChangeRoleDTO roleDTO = createRoleDTO();
        doReturn(authorities("ROLE_USER")).when(userDetails).getAuthorities();

        ModelAndView result = adminController.changeUserRoles(roleDTO, 1L, userDetails, bindingResult);

        assertEquals("redirect:/admin/details/byId/1", result.getViewName());
        verify(profileService, never()).changeRoles(roleDTO);
        verify(bindingResult, never()).hasErrors();
    }

    @Test
    void changeUserRoles_ShouldNotChangeRoles_WhenBindingHasErrors() {
        ProfileChangeRoleDTO roleDTO = createRoleDTO();
        doReturn(authorities("ROLE_ADMIN")).when(userDetails).getAuthorities();
        when(bindingResult.hasErrors()).thenReturn(true);

        ModelAndView result = adminController.changeUserRoles(roleDTO, 1L, userDetails, bindingResult);

        assertEquals("redirect:/admin/details/byId/1", result.getViewName());
        verify(profileService, never()).changeRoles(roleDTO);
    }

    @Test
    void profileChangeRoleDTO_ShouldReturnEmptyDto() {
        ProfileChangeRoleDTO result = adminController.profileChangeRoleDTO();

        assertEquals(0L, result.getId());
        assertEquals(null, result.getRoleType());
    }

    @Test
    void profiles_ShouldReturnAdminAllProfilesViewWithProfilesPage() {
        Page<ProfileAllDTO> profilesPage = new PageImpl<>(List.of(new ProfileAllDTO()));
        when(profileService.findAllUsers(Pageable.unpaged(), userDetails)).thenReturn(profilesPage);

        ModelAndView result = adminController.profiles(Pageable.unpaged(), userDetails);

        assertEquals("adminAllProfiles", result.getViewName());
        assertSame(profilesPage, result.getModel().get("allProfiles"));
        verify(profileService).findAllUsers(Pageable.unpaged(), userDetails);
    }

    @Test
    void getServerInfo_ShouldReturnServerInfoViewWithExpectedModelAttributes() {
        setupServerInfoMocks();

        ModelAndView result = adminController.getServerInfo(null);

        assertEquals("serverInfo", result.getViewName());
        assertTrue(result.getModel().containsKey("freeMemory"));
        assertTrue(result.getModel().containsKey("usedMemory"));
        assertTrue(result.getModel().containsKey("totalMemory"));
        assertEquals("Intel Test CPU", result.getModel().get("cpu"));
        assertEquals(String.format("%.2f", 12.3456) + " %", result.getModel().get("cpuLoad"));
        assertEquals("01:02:03:04", result.getModel().get("uptime"));
        assertEquals("1.2.3", result.getModel().get("versionApp"));
        assertEquals(100L, result.getModel().get("counter"));
        assertEquals(20L, result.getModel().get("countLastDayVisitor"));
        assertEquals(5L, result.getModel().get("newUserForToday"));
        assertEquals(7L, result.getModel().get("allReservoir"));
        assertEquals(8L, result.getModel().get("allUsers"));
        assertEquals(9L, result.getModel().get("allPictureCloudinary"));
        assertEquals(10L, result.getModel().get("allFishList"));
        assertEquals("eth0", result.getModel().get("networkName"));
        assertEquals("2 MB", result.getModel().get("bytesSent"));
        assertEquals("3 MB", result.getModel().get("bytesReceived"));
    }

    private void setupServerInfoMocks() {
        when(systemInfo.getHardware()).thenReturn(hardware);
        when(hardware.getProcessor()).thenReturn(processor);
        when(processor.getProcessorIdentifier()).thenReturn(processorIdentifier);
        when(processorIdentifier.getName()).thenReturn("Intel Test CPU");
        when(processor.getSystemCpuLoad(1000)).thenReturn(0.123456);
        when(serverInfoService.getUptime()).thenReturn("01:02:03:04");
        when(appInfo.getAppVersion()).thenReturn("1.2.3");
        when(ipAddressService.findAllVisits()).thenReturn(100L);
        when(ipAddressService.findLastDayVisitor()).thenReturn(20L);
        when(ipAddressService.findNewUsersForToday()).thenReturn(5L);
        when(serverInfoService.countAllReservoir()).thenReturn(7L);
        when(serverInfoService.countAllUsers()).thenReturn(8L);
        when(serverInfoService.countAllPictureCloudinary()).thenReturn(9L);
        when(serverInfoService.countFishList()).thenReturn(10L);
        when(hardware.getNetworkIFs()).thenReturn(List.of(networkIF));
        when(networkIF.getName()).thenReturn("eth0");
        when(networkIF.getBytesSent()).thenReturn(2L * 1024 * 1024);
        when(networkIF.getBytesRecv()).thenReturn(3L * 1024 * 1024);
    }

    private static ProfileChangeRoleDTO createRoleDTO() {
        ProfileChangeRoleDTO roleDTO = new ProfileChangeRoleDTO();
        roleDTO.setId(1L);
        roleDTO.setRoleType(RoleType.MODERATOR);
        return roleDTO;
    }

    private static Collection<? extends GrantedAuthority> authorities(String authority) {
        return List.of(new SimpleGrantedAuthority(authority));
    }
}
