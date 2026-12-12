package com.unihelper.app.ui.materials;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.unihelper.app.R;
import com.unihelper.app.data.model.MaterialGroup;
import com.unihelper.app.data.model.MaterialItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SortedMaterialsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ITEM = 1;

    private final List<Object> rows = new ArrayList<>();
    private final MaterialsAdapter.MaterialListener listener;

    public SortedMaterialsAdapter(MaterialsAdapter.MaterialListener listener) {
        this.listener = listener;
    }

    public void setGroupedData(List<MaterialGroup> groups, List<MaterialItem> flatItems) {
        rows.clear();
        if (!groups.isEmpty()) {
            for (MaterialGroup g : groups) {
                rows.add(g.groupName + " (" + g.count + ")");
                rows.addAll(g.items);
            }
        } else {
            rows.addAll(flatItems);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return (rows.get(position) instanceof String) ? TYPE_HEADER : TYPE_ITEM;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            return new HeaderVH(inf.inflate(R.layout.item_group_header, parent, false));
        }
        return new MaterialsAdapter.VH(inf.inflate(R.layout.item_material, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof HeaderVH) {
            ((HeaderVH) holder).tvHeader.setText((String) rows.get(position));
            return;
        }
        MaterialsAdapter.VH h = (MaterialsAdapter.VH) holder;
        MaterialItem m = (MaterialItem) rows.get(position);
        h.tvTitle.setText(m.title + " [" + m.fileType.toUpperCase(Locale.ROOT) + "]");
        h.tvMeta.setText(m.university + " • " + m.direction + "\nАвтор: " + m.materialAuthor);
        h.tvDesc.setText(m.description);
        h.tvRating.setText(String.format(Locale.US, "Рейтинг: %.2f / 5 (%d)", m.avgRating, m.ratingsCount));
        h.btnDownload.setOnClickListener(v -> listener.onDownload(m));
        h.btnRate.setOnClickListener(v -> listener.onRate(m));
        h.btnReport.setOnClickListener(v -> listener.onReport(m));
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static class HeaderVH extends RecyclerView.ViewHolder {
        TextView tvHeader;
        HeaderVH(@NonNull View v) {
            super(v);
            tvHeader = v.findViewById(R.id.tvGroupHeader);
        }
    }
}