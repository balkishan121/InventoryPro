import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.BufferedWriter;
import java.io.FileWriter;
import java.sql.*;
import java.util.Vector;
import java.util.regex.Pattern;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public class ProductAppSwing extends JFrame {
    
    // --- DB CONFIG: change these to your settings ---
    private static final String DB_URL = "jdbc:mysql://localhost:3306/inventory_db?useSSL=false&serverTimezone=UTC";
    private static final String DB_USER = "root";
    private static final String DB_PASS = "Balkishan@121";
    // -------------------------------------------------

    private JTextField txtName = new JTextField(20);
    private JTextField txtPrice = new JTextField(10);
    private JTextField txtQty = new JTextField(6);
    private JTextField txtSearch = new JTextField(20);

    private DefaultTableModel tableModel;
    private JTable table;
    private JLabel statusBar = new JLabel("Ready");

    private TableRowSorter<DefaultTableModel> rowSorter;

    public ProductAppSwing() {
        super("Product Manager — Enhanced (Swing + MySQL)");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(800, 520);
        setLocationRelativeTo(null);

        // Use Nimbus look & feel if available
        try { for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
            if ("Nimbus".equals(info.getName())) { UIManager.setLookAndFeel(info.getClassName()); break; }
        }} catch (Exception ignored) {}
  setLayout(new BorderLayout());

  

        // Top form panel
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(6,6,6,6);
        c.anchor = GridBagConstraints.WEST;

        c.gridx = 0; c.gridy = 0; form.add(new JLabel("Name:"), c);
        c.gridx = 1; form.add(txtName, c);

        c.gridx = 0; c.gridy = 1; form.add(new JLabel("Price (₹):"), c);
        c.gridx = 1; form.add(txtPrice, c);

        c.gridx = 0; c.gridy = 2; form.add(new JLabel("Quantity:"), c);
        c.gridx = 1; form.add(txtQty, c);

        // Buttons
        JButton btnAdd = new JButton("Add (Ctrl+N)");
        JButton btnUpdate = new JButton("Update (Ctrl+U)");
        JButton btnDelete = new JButton("Delete (Ctrl+D)");
        JButton btnExport = new JButton("Export CSV (Ctrl+E)");
        JButton btnRefresh = new JButton("Refresh");
        JButton btnLogin = new JButton("Login");
     

        btnLogin.addActionListener(new ActionListener() {
    public void actionPerformed(ActionEvent e) {
        login();
        btnLogin.setVisible(true);

    }
});

        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnPanel.add(btnAdd); btnPanel.add(btnUpdate); btnPanel.add(btnDelete);
        btnPanel.add(btnExport); btnPanel.add(btnRefresh); btnPanel.add(btnLogin);  

        c.gridx = 0; c.gridy = 3; c.gridwidth = 2; form.add(btnPanel, c);

        // Search
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(txtSearch);

        // Table
        tableModel = new DefaultTableModel(new String[]{"ID","Name","Price","Quantity"}, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; } // read-only
        };
        table = new JTable(tableModel);
        // hide ID column visually but keep it in model
        table.getColumnModel().getColumn(0).setMinWidth(0);
        table.getColumnModel().getColumn(0).setMaxWidth(0);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        rowSorter = new TableRowSorter<>(tableModel);
        table.setRowSorter(rowSorter);

        JScrollPane scroll = new JScrollPane(table);

        // Layout top + table + search
        JPanel top = new JPanel(new BorderLayout());
        top.add(form, BorderLayout.WEST);
        top.add(searchPanel, BorderLayout.SOUTH);

        add(top, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
        add(statusBar, BorderLayout.SOUTH);

        // --- Event handlers ---
        btnAdd.addActionListener(e -> addProduct());
        btnUpdate.addActionListener(e -> updateProduct());
        btnDelete.addActionListener(e -> deleteProduct());
        btnRefresh.addActionListener(e -> loadProductsFromDB());
        btnExport.addActionListener(e -> exportToCSV());

        // Table row click -> load into fields
        table.getSelectionModel().addListSelectionListener(ev -> {
            if (!ev.getValueIsAdjusting() && table.getSelectedRow() != -1) {
                int viewRow = table.getSelectedRow();
                int modelRow = table.convertRowIndexToModel(viewRow);
                txtName.setText(tableModel.getValueAt(modelRow, 1).toString());
                txtPrice.setText(tableModel.getValueAt(modelRow, 2).toString());
                txtQty.setText(tableModel.getValueAt(modelRow, 3).toString());
            }
        });

        // Search/filter live
      txtSearch.getDocument().addDocumentListener(new DocumentListener() {
    public void insertUpdate(DocumentEvent e) {
        searchFilter();
    }

    public void removeUpdate(DocumentEvent e) {
        searchFilter();
    }

    
    public void changedUpdate(DocumentEvent e) {
        searchFilter();
    }

    private void searchFilter() {
        String text = txtSearch.getText();
        if (text.trim().length() == 0) {
            rowSorter.setRowFilter(null);
        } else {
            rowSorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(text)));
        }
    }
});


        // Keyboard shortcuts
        setupKeyBindings(btnAdd, btnUpdate, btnDelete, btnExport);

        // initial load
        loadProductsFromDB();
    }

    // --- DB utility ---
    private Connection getConn() throws SQLException {
        return DriverManager.getConnection(DB_URL, DB_USER, DB_PASS);
    }

    private void loadProductsFromDB() {
        SwingUtilities.invokeLater(() -> {
            tableModel.setRowCount(0);
            try (Connection conn = getConn();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, name, price, quantity FROM products ORDER BY id")) {
                while (rs.next()) {
                    Vector<Object> row = new Vector<>();
                    row.add(rs.getInt("id"));
                    row.add(rs.getString("name"));
                    row.add(rs.getDouble("price"));
                    row.add(rs.getInt("quantity"));
                    tableModel.addRow(row);
                }
                statusBar.setText("Loaded products. (" + tableModel.getRowCount() + ")");
            } catch (SQLException ex) {
                showError("Error loading products: " + ex.getMessage());
            }
        });
    }

    private void addProduct() {
        String name = txtName.getText().trim();
        String priceStr = txtPrice.getText().trim();
        String qtyStr = txtQty.getText().trim();
        if (name.isEmpty() || priceStr.isEmpty() || qtyStr.isEmpty()) {
            showError("Please fill Name, Price and Quantity.");
            return;
        }
        double price; int qty;
        try { price = Double.parseDouble(priceStr); qty = Integer.parseInt(qtyStr); }
        catch (NumberFormatException nfe) { showError("Invalid number for price or quantity."); return; }

        String sql = "INSERT INTO products(name, price, quantity) VALUES (?, ?, ?)";
        try (Connection conn = getConn(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name); ps.setDouble(2, price); ps.setInt(3, qty);
            int r = ps.executeUpdate();
            if (r > 0) {
                statusBar.setText("Product added: " + name);
                clearInputs();
                loadProductsFromDB();
            }
        } catch (SQLException ex) { showError("Error adding product: " + ex.getMessage()); }
    }

    private void updateProduct() {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) { showError("Select a product to update."); return; }
        int modelRow = table.convertRowIndexToModel(viewRow);
        int id = (int) tableModel.getValueAt(modelRow, 0);

        String name = txtName.getText().trim();
        String priceStr = txtPrice.getText().trim();
        String qtyStr = txtQty.getText().trim();
        if (name.isEmpty() || priceStr.isEmpty() || qtyStr.isEmpty()) {
            showError("Please fill Name, Price and Quantity.");
            return;
        }
        double price; int qty;
        try { price = Double.parseDouble(priceStr); qty = Integer.parseInt(qtyStr); }
        catch (NumberFormatException nfe) { showError("Invalid number for price or quantity."); return; }

        String sql = "UPDATE products SET name=?, price=?, quantity=? WHERE id=?";
        try (Connection conn = getConn(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name); ps.setDouble(2, price); ps.setInt(3, qty); ps.setInt(4, id);
            int r = ps.executeUpdate();
            if (r > 0) {
                statusBar.setText("Product updated: " + name);
                clearInputs();
                loadProductsFromDB();
            }
        } catch (SQLException ex) { showError("Error updating product: " + ex.getMessage()); }
    }

    private void deleteProduct() {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) { showError("Select a product to delete."); return; }
        int modelRow = table.convertRowIndexToModel(viewRow);
        int id = (int) tableModel.getValueAt(modelRow, 0);
        String name = tableModel.getValueAt(modelRow, 1).toString();

        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete product '" + name + "'?", "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        String sql = "DELETE FROM products WHERE id=?";
        try (Connection conn = getConn(); PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            int r = ps.executeUpdate();
            if (r > 0) {
                statusBar.setText("Product deleted: " + name);
                clearInputs();
                loadProductsFromDB();
            }
        } catch (SQLException ex) { showError("Error deleting: " + ex.getMessage()); }
    }

    private void exportToCSV() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save as CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files", "csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        String path = chooser.getSelectedFile().getAbsolutePath();
        if (!path.toLowerCase().endsWith(".csv")) path += ".csv";

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(path))) {
            // header
            bw.write("ID,Name,Price,Quantity\n");
            try (Connection conn = getConn();
                 Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, name, price, quantity FROM products ORDER BY id")) {
                while (rs.next()) {
                    bw.write(rs.getInt(1) + "," +
                             escapeCsv(rs.getString(2)) + "," +
                             rs.getDouble(3) + "," +
                             rs.getInt(4) + "\n");
                }
            }
            statusBar.setText("Exported to " + path);
            JOptionPane.showMessageDialog(this, "Exported to: " + path);
        } catch (Exception ex) { showError("Export failed: " + ex.getMessage()); }
    }

    private String escapeCsv(String s) {
        if (s == null) return "";
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
    private void login ()
    {
        LoginPage loginPage = new LoginPage();
         loginPage.setVisible(true);
          this.dispose();
    }

    private void clearInputs() {
        txtName.setText(""); txtPrice.setText(""); txtQty.setText("");
        table.clearSelection();
    }

    private void showError(String msg) {
        statusBar.setText("Error: " + msg);
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    private void setupKeyBindings(JButton add, JButton update, JButton delete, JButton export) {
        KeyStroke addKS = KeyStroke.getKeyStroke(KeyEvent.VK_N, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        KeyStroke updKS = KeyStroke.getKeyStroke(KeyEvent.VK_U, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        KeyStroke delKS = KeyStroke.getKeyStroke(KeyEvent.VK_D, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        KeyStroke expKS = KeyStroke.getKeyStroke(KeyEvent.VK_E, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());

        JRootPane root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(addKS, "add");
        root.getActionMap().put("add", new AbstractAction() { public void actionPerformed(ActionEvent e) { add.doClick(); } });

        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(updKS, "update");
        root.getActionMap().put("update", new AbstractAction() { public void actionPerformed(ActionEvent e) { update.doClick(); } });

        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(delKS, "delete");
        root.getActionMap().put("delete", new AbstractAction() { public void actionPerformed(ActionEvent e) { delete.doClick(); } });

        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(expKS, "export");
        root.getActionMap().put("export", new AbstractAction() { public void actionPerformed(ActionEvent e) { export.doClick(); } });
    }

    // Simple listener helper
    private interface SimpleDocumentListener extends javax.swing.event.DocumentListener {
        void changed();
        @Override default void insertUpdate(javax.swing.event.DocumentEvent e) { changed(); }
        @Override default void removeUpdate(javax.swing.event.DocumentEvent e) { changed(); }
        @Override default void changedUpdate(javax.swing.event.DocumentEvent e) { changed(); }
        static SimpleDocumentListener of(Runnable r) { return () -> r.run(); }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ProductAppSwing app = new ProductAppSwing();
            app.setVisible(true);
        });
    }

    private static abstract class SimpleDocumentListenerImpl implements SimpleDocumentListener {

        public SimpleDocumentListenerImpl() {
        }
    }
}
