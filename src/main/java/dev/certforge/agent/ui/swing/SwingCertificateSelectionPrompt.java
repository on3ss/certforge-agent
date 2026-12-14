package dev.certforge.agent.ui.swing;

import dev.certforge.agent.prompt.CertificateSelectionPrompt;
import dev.certforge.agent.token.TokenCertificate;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;
import java.util.Optional;

public class SwingCertificateSelectionPrompt
        implements CertificateSelectionPrompt {

    @Override
    public Optional<TokenCertificate> select(
            List<TokenCertificate> certificates
    ) {
        return SwingUi.call(() -> showSelectionDialog(certificates));
    }

    public Optional<TokenCertificate> showSelectionDialog(
            List<TokenCertificate> certificates
    ) {
        if (certificates == null || certificates.isEmpty()) {
            return Optional.empty();
        }

        JList<TokenCertificate> list = new JList<>(
                certificates.toArray(TokenCertificate[]::new)
        );

        list.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        list.setCellRenderer(new CertificateRenderer());
        list.setSelectedIndex(0);
        list.setFixedCellHeight(-1);

        JScrollPane scrollPane = new JScrollPane(list);
        scrollPane.setPreferredSize(new Dimension(620, 330));

        JLabel title = new JLabel("Select signing certificate");
        title.putClientProperty(
                "FlatLaf.styleClass", "h2"
        );

        JLabel description = new JLabel(
                "Choose the certificate associated with your signing token."
        );

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(title);
        header.add(Box.createVerticalStrut(8));
        header.add(description);

        JButton cancel = new JButton("Cancel");
        JButton select = new JButton("Continue");

        select.putClientProperty(
                "JButton.buttonType", "default"
        );

        JPanel actions = new JPanel(
                new FlowLayout(FlowLayout.RIGHT)
        );

        actions.add(cancel);
        actions.add(select);

        JDialog dialog = new JDialog(
                (Frame) null,
                "CertForge - Certificates",
                true
        );

        dialog.setDefaultCloseOperation(
                WindowConstants.DISPOSE_ON_CLOSE
        );

        final TokenCertificate[] result = {null};

        select.addActionListener(e -> {
            result[0] = list.getSelectedValue();
            dialog.dispose();
        });

        cancel.addActionListener(e -> dialog.dispose());

        list.addListSelectionListener(e -> {
            select.setEnabled(list.getSelectedValue() != null);
        });

        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBorder(new EmptyBorder(24, 24, 20, 24));

        root.add(header, BorderLayout.NORTH);
        root.add(scrollPane, BorderLayout.CENTER);
        root.add(actions, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.getRootPane().setDefaultButton(select);
        dialog.pack();
        dialog.setMinimumSize(new Dimension(650, 400));
        dialog.setLocationRelativeTo(null);
        dialog.setVisible(true);

        return Optional.ofNullable(result[0]);
    }
}