package controller.api;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.persistence.EntityManager;
import javax.servlet.ServletException;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import model.ChiTietVe;
import model.Ve;
import service.TicketService;
import service.TrainTickService;
import util.HibernateUtil;

@WebServlet(urlPatterns = { "/api/tickets", "/api/tickets/detail", "/api/tickets/cancel" })
public class ApiTicketController extends HttpServlet {
    private static final long serialVersionUID = 1L;
    private final TicketService ticketService = new TicketService();
    private final TrainTickService trainTickService = new TrainTickService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String path = request.getServletPath();

        if ("/api/tickets".equals(path)) {
            list(request, response);
        } else if ("/api/tickets/detail".equals(path)) {
            detail(request, response);
        } else {
            ApiUtil.notFound(response, "API khong ton tai");
        }
    }
    
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        String path = request.getServletPath();

        if ("/api/tickets/cancel".equals(path)) {
            cancelTicket(request, response);
        } else {
            ApiUtil.notFound(response, "API khong ton tai");
        }
    }

    private void list(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String userId = request.getParameter("userId");
        if (ApiUtil.isBlank(userId)) {
            Object sessionUserId = request.getSession(false) == null ? null : request.getSession(false).getAttribute("userId");
            userId = sessionUserId == null ? null : String.valueOf(sessionUserId);
        }
        if (ApiUtil.isBlank(userId)) {
            ApiUtil.badRequest(response, "Thieu ma nguoi dung");
            return;
        }

        String statusGroup = request.getParameter("statusGroup");
        String status = request.getParameter("status");

        EntityManager em = HibernateUtil.getEntityManager();
        try {
            StringBuilder sql = new StringBuilder();
            sql.append("SELECT v.ID, v.ngayDat, v.tongTien, v.trangThaiVe, ");
            sql.append("u.ID AS idNguoiDat, u.hoTen AS tenNguoiDat, u.email AS emailNguoiDat, u.sdt AS sdtNguoiDat, ");
            sql.append("ct.ID AS idChuyenTau, tau.tenTau, gaDi.tenGa AS gaDi, gaDen.tenGa AS gaDen, ");
            sql.append("ct.ngayGioKhoiHanh, ct.ngayGioDen, ");
            sql.append("GROUP_CONCAT(DISTINCT CONCAT('T', toa.soToa, '-', gn.viTriGhe) ORDER BY toa.soToa, gn.viTriGhe SEPARATOR ', ') AS ghe, ");
            sql.append("COUNT(DISTINCT dg.ID) AS soDanhGia ");
            sql.append("FROM `Ve` v ");
            sql.append("JOIN `User` u ON v.idNguoiDat = u.ID ");
            sql.append("LEFT JOIN `ChiTietVe` ctv ON ctv.idVe = v.ID ");
            sql.append("LEFT JOIN `GheChuyen` gc ON ctv.idGheChuyen = gc.ID ");
            sql.append("LEFT JOIN `GheNgoi` gn ON gc.idGhe = gn.ID ");
            sql.append("LEFT JOIN `ToaTau` toa ON gn.idToa = toa.ID ");
            sql.append("LEFT JOIN `ChuyenTau` ct ON gc.idChuyenTau = ct.ID ");
            sql.append("LEFT JOIN `Tau` tau ON ct.idTau = tau.ID ");
            sql.append("LEFT JOIN `TuyenDuong` td ON ct.idTuyenDuong = td.ID ");
            sql.append("LEFT JOIN `GaTau` gaDi ON td.idGaDi = gaDi.ID ");
            sql.append("LEFT JOIN `GaTau` gaDen ON td.idGaDen = gaDen.ID ");
            sql.append("LEFT JOIN `DanhGia` dg ON dg.idVe = v.ID ");
            sql.append("WHERE v.idNguoiDat = ? ");

            if ("upcoming".equalsIgnoreCase(statusGroup)) {
                sql.append("AND UPPER(v.trangThaiVe) = 'DA_THANH_TOAN' ");
                sql.append("AND ct.ngayGioKhoiHanh > NOW() ");
            } else if ("pending".equalsIgnoreCase(statusGroup)) {
                sql.append("AND UPPER(v.trangThaiVe) = 'CHO_THANH_TOAN' ");
            } else if ("cancelled".equalsIgnoreCase(statusGroup)) {
                sql.append("AND UPPER(v.trangThaiVe) = 'DA_HUY' ");
            } else if ("completed".equalsIgnoreCase(statusGroup)) {
                sql.append("AND UPPER(v.trangThaiVe) = 'HOAN_THANH' ");
            } else if (!ApiUtil.isBlank(status)) {
                sql.append("AND UPPER(v.trangThaiVe) = UPPER(?) ");
            }

            sql.append("GROUP BY v.ID, v.ngayDat, v.tongTien, v.trangThaiVe, u.ID, u.hoTen, u.email, u.sdt, ");
            sql.append("ct.ID, tau.tenTau, gaDi.tenGa, gaDen.tenGa, ct.ngayGioKhoiHanh, ct.ngayGioDen ");
            sql.append("ORDER BY v.ngayDat DESC, v.ID DESC");

            javax.persistence.Query query = em.createNativeQuery(sql.toString());
            query.setParameter(1, userId.trim());
            if (ApiUtil.isBlank(statusGroup) && !ApiUtil.isBlank(status)) {
                query.setParameter(2, status.trim());
            }

            List<?> rows = query.getResultList();
            List<Map<String, Object>> data = new ArrayList<Map<String, Object>>();
            for (Object rowObj : rows) {
                Object[] r = (Object[]) rowObj;
                Map<String, Object> item = new HashMap<String, Object>();
                item.put("id", value(r[0]));
                item.put("ngayDat", r[1]);
                item.put("tongTien", value(r[2]));
                item.put("trangThaiVe", value(r[3]));
                item.put("idNguoiDat", value(r[4]));
                item.put("hoTenNguoiDat", value(r[5]));
                item.put("emailNguoiDat", value(r[6]));
                item.put("sdtNguoiDat", value(r[7]));
                item.put("idChuyenTau", value(r[8]));
                item.put("tenTau", value(r[9]));
                item.put("gaDi", value(r[10]));
                item.put("gaDen", value(r[11]));
                item.put("ngayGioKhoiHanh", r[12]);
                item.put("ngayGioDen", r[13]);
                item.put("ghe", value(r[14]));
                int reviewCount = 0;
                if (r[15] instanceof Number) {
                    reviewCount = ((Number) r[15]).intValue();
                } else if (r[15] != null) {
                    try { reviewCount = Integer.parseInt(String.valueOf(r[15])); } catch (Exception ignored) {}
                }
                item.put("hasReview", reviewCount > 0);
                item.put("soDanhGia", reviewCount);
                data.add(item);
            }
            ApiUtil.ok(response, data);
        } catch (Exception e) {
            e.printStackTrace();
            ApiUtil.serverError(response, "Loi lay danh sach ve: " + e.getMessage());
        } finally {
            em.close();
        }
    }
    
    private void cancelTicket(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String ticketId = request.getParameter("ticketId");

        if (ApiUtil.isBlank(ticketId)) {
            ticketId = request.getParameter("idVe");
        }

        if (ApiUtil.isBlank(ticketId)) {
            try {
                com.google.gson.JsonObject json = ApiUtil.readJson(request);
                ticketId = ApiUtil.getString(json, "ticketId");

                if (ApiUtil.isBlank(ticketId)) {
                    ticketId = ApiUtil.getString(json, "idVe");
                }
            } catch (Exception e) {
            }
        }

        if (ApiUtil.isBlank(ticketId)) {
            ApiUtil.badRequest(response, "Thieu ma ve");
            return;
        }

        boolean success = trainTickService.cancelTicket(ticketId);

        if (!success) {
            ApiUtil.badRequest(response, "Huy ve that bai. Kiem tra ma ve hoac trang thai ve.");
            return;
        }

        Map<String, Object> data = new HashMap<String, Object>();
        data.put("ticketId", ticketId);
        data.put("message", "Huy ve thanh cong");

        ApiUtil.ok(response, data);
    }

    private void detail(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String idVe = request.getParameter("idVe");
        if (ApiUtil.isBlank(idVe)) {
            idVe = request.getParameter("ticketId");
        }
        if (ApiUtil.isBlank(idVe)) {
            ApiUtil.badRequest(response, "Thieu ma ve");
            return;
        }

        EntityManager em = HibernateUtil.getEntityManager();
        try {
            String sql = "SELECT " +
                         "v.ID, v.ngayDat, v.tongTien, v.trangThaiVe, " +
                         "u.ID AS idNguoiDat, u.hoTen AS hoTenNguoiDat, u.email AS emailNguoiDat, u.sdt AS sdtNguoiDat, " +
                         "ct.ID AS idChuyenTau, tau.tenTau, " +
                         "gaDi.tenGa AS gaDi, gaDen.tenGa AS gaDen, " +
                         "ct.ngayGioKhoiHanh, ct.ngayGioDen, " +
                         "GROUP_CONCAT(DISTINCT CONCAT('T', toa.soToa, '-', gn.viTriGhe) ORDER BY toa.soToa, gn.viTriGhe SEPARATOR ', ') AS ghe, " +
                         "GROUP_CONCAT(DISTINCT hk.hoTen ORDER BY hk.id SEPARATOR ', ') AS danhSachHanhKhach, " +
                         "GROUP_CONCAT(DISTINCT hk.CCCD ORDER BY hk.id SEPARATOR ', ') AS danhSachCCCD, " +
                         "GROUP_CONCAT(DISTINCT hk.sdt ORDER BY hk.id SEPARATOR ', ') AS danhSachSDT, " +
                         "COUNT(DISTINCT dg.ID) AS soDanhGia, dg.noiDung AS danhGiaNoiDung, dg.soSao AS danhGiaSoSao, dg.phanHoi AS danhGiaPhanHoi " +
                         "FROM `Ve` v " +
                         "JOIN `User` u ON v.idNguoiDat = u.ID " +
                         "LEFT JOIN `ChiTietVe` ctv ON ctv.idVe = v.ID " +
                         "LEFT JOIN `GheChuyen` gc ON ctv.idGheChuyen = gc.ID " +
                         "LEFT JOIN `GheNgoi` gn ON gc.idGhe = gn.ID " +
                         "LEFT JOIN `ToaTau` toa ON gn.idToa = toa.ID " +
                         "LEFT JOIN `ChuyenTau` ct ON gc.idChuyenTau = ct.ID " +
                         "LEFT JOIN `Tau` tau ON ct.idTau = tau.ID " +
                         "LEFT JOIN `TuyenDuong` td ON ct.idTuyenDuong = td.ID " +
                         "LEFT JOIN `GaTau` gaDi ON td.idGaDi = gaDi.ID " +
                         "LEFT JOIN `GaTau` gaDen ON td.idGaDen = gaDen.ID " +
                         "LEFT JOIN `HanhKhach` hk ON ctv.idHanhKhach = hk.ID " +
                         "LEFT JOIN `DanhGia` dg ON dg.idVe = v.ID " +
                         "WHERE v.ID = ? " +
                         "GROUP BY v.ID, v.ngayDat, v.tongTien, v.trangThaiVe, " +
                         "u.ID, u.hoTen, u.email, u.sdt, " +
                         "ct.ID, tau.tenTau, gaDi.tenGa, gaDen.tenGa, " +
                         "ct.ngayGioKhoiHanh, ct.ngayGioDen, " +
                         "dg.noiDung, dg.soSao, dg.phanHoi";

            javax.persistence.Query query = em.createNativeQuery(sql);
            query.setParameter(1, idVe.trim());
            
            List<?> rows = query.getResultList();
            if (rows.isEmpty()) {
                ApiUtil.notFound(response, "Khong tim thay ve");
                return;
            }
            
            Object[] r = (Object[]) rows.get(0);
            Map<String, Object> data = new HashMap<String, Object>();
            
            data.put("id", value(r[0]));
            data.put("ngayDat", r[1]);
            data.put("tongTien", value(r[2]));
            data.put("trangThaiVe", value(r[3]));
            
            data.put("idNguoiDat", value(r[4]));
            data.put("hoTenNguoiDat", value(r[5]));
            data.put("emailNguoiDat", value(r[6]));
            data.put("sdtNguoiDat", value(r[7]));
            
            data.put("idChuyenTau", value(r[8]));
            data.put("tenTau", value(r[9]));
            data.put("gaDi", value(r[10]));
            data.put("gaDen", value(r[11]));
            data.put("ngayGioKhoiHanh", r[12]);
            data.put("ngayGioDen", r[13]);
            data.put("ghe", value(r[14]));
            
            data.put("danhSachHanhKhach", value(r[15]));
            data.put("danhSachCCCD", value(r[16]));
            data.put("danhSachSDT", value(r[17]));
            
            int reviewCount = 0;
            if (r[18] instanceof Number) {
                reviewCount = ((Number) r[18]).intValue();
            } else if (r[18] != null) {
                try { reviewCount = Integer.parseInt(String.valueOf(r[18])); } catch (Exception ignored) {}
            }
            data.put("hasReview", reviewCount > 0);
            data.put("soDanhGia", reviewCount);
            data.put("danhGiaNoiDung", value(r[19]));
            data.put("danhGiaSoSao", r[20]);
            data.put("danhGiaPhanHoi", value(r[21]));
            
            List<Map<String, Object>> chiTietList = getChiTietVeDetails(em, idVe);
            data.put("chiTietVe", chiTietList);
            
            ApiUtil.ok(response, data);
        } catch (Exception e) {
            e.printStackTrace();
            ApiUtil.serverError(response, "Loi lay chi tiet ve: " + e.getMessage());
        } finally {
            em.close();
        }
    }
    
    private List<Map<String, Object>> getChiTietVeDetails(EntityManager em, String idVe) {
        List<Map<String, Object>> detailList = new ArrayList<Map<String, Object>>();
        try {
            String sql = "SELECT " +
                         "ctv.id, " +
                         "hk.hoTen AS tenHanhKhach, " +
                         "hk.CCCD, " +
                         "hk.ngaySinh, " +
                         "hk.sdt AS sdtHanhKhach, " +
                         "toa.soToa, " +
                         "gn.viTriGhe, " +
                         "toa.loaiToa, " +
                         "gc.gia AS giaGhe " +
                         "FROM ChiTietVe ctv " +
                         "JOIN HanhKhach hk ON ctv.idHanhKhach = hk.ID " +
                         "JOIN GheChuyen gc ON ctv.idGheChuyen = gc.ID " +
                         "JOIN GheNgoi gn ON gc.idGhe = gn.ID " +
                         "JOIN ToaTau toa ON gn.idToa = toa.ID " +
                         "WHERE ctv.idVe = ?";
            
            javax.persistence.Query query = em.createNativeQuery(sql);
            query.setParameter(1, idVe);
            
            List<?> rows = query.getResultList();
            for (Object rowObj : rows) {
                Object[] r = (Object[]) rowObj;
                Map<String, Object> item = new HashMap<String, Object>();
                item.put("id", value(r[0]));
                item.put("tenHanhKhach", value(r[1]));
                item.put("CCCD", value(r[2]));
                item.put("ngaySinh", r[3]);
                item.put("sdtHanhKhach", value(r[4]));
                item.put("soToa", r[5]);
                item.put("viTriGhe", value(r[6]));
                item.put("loaiToa", value(r[7]));
                item.put("giaGhe", value(r[8]));
                detailList.add(item);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return detailList;
    }

    private Map<String, Object> ticketToMap(Ve ve) {
        Map<String, Object> item = new HashMap<String, Object>();
        item.put("id", ve.getId());
        item.put("ngayDat", ve.getNgayDat());
        item.put("tongTien", ve.getTongTien() == null ? null : ve.getTongTien().toPlainString());
        item.put("trangThaiVe", ve.getTrangThaiVe());
        if (ve.getNguoiDat() != null) {
            item.put("idNguoiDat", ve.getNguoiDat().getId());
            item.put("hoTenNguoiDat", ve.getNguoiDat().getHoTen());
        }
        return item;
    }

    private String value(Object obj) {
        return obj == null ? null : String.valueOf(obj);
    }
}