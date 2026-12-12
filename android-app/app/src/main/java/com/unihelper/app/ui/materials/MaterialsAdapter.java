package com.unihelper.app.ui.materials;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.unihelper.app.R;
import com.unihelper.app.data.model.MaterialItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MaterialsAdapter extends RecyclerView.Adapter<MaterialsAdapter.VH> {

    public interface MaterialListener {
        void onDownload(MaterialItem item);
        void onRate(MaterialItem item);
        void onReport(MaterialItem item);
    }

    private final List<MaterialItem> items = new ArrayList<>();
    private final MaterialListener listener;

    public MaterialsAdapter(MaterialListener listener) {
        this.listener = listener;
    }

    public void setItems(List<MaterialItem> list) {
        items.clear();
        items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_material, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        MaterialItem m = items.get(position);
        h.tvTitle.setText(m.title + " [" + m.fileType.toUpperCase(Locale.ROOT) + "]");
        h.tvMeta.setText(m.university + " • " + m.direction + "\nАвтор: " + m.materialAuthor + " | Загрузил: " + m.uploaderName);
        h.tvDesc.setText(m.description);
        String myRateText = m.myRating != null ? " (Ваша: " + m.myRating + ")" : "";
        h.tvRating.setText(String.format(Locale.US, "Рейтинг: %.2f / 5 (%d оценок)%s", m.avgRating, m.ratingsCount, myRateText));

        h.btnDownload.setOnClickListener(v -> listener.onDownload(m));
        h.btnRate.setOnClickListener(v -> listener.onRate(m));
        h.btnReport.setOnClickListener(v -> listener.onReport(m));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        TextView tvTitle, tvMeta, tvDesc, tvRating;
        Button btnDownload, btnRate, btnReport;

        VH(@NonNull View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvMaterialTitle);
            tvMeta = v.findViewById(R.id.tvMaterialMeta);
            tvDesc = v.findViewById(R.id.tvMaterialDesc);
            tvRating = v.findViewById(R.id.tvMaterialRating);
            btnDownload = v.findViewById(R.id.btnDownloadMaterial);
            btnRate = v.findViewById(R.id.btnRateMaterial);
            btnReport = v.findViewById(R.id.btnReportMaterial);
        }
    }
}